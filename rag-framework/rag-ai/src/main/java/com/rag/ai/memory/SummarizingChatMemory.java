package com.rag.ai.memory;

import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.task.TaskExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 支持对话摘要的 ChatMemory 包装器
 * <p>
 * 实现滑动窗口 + 对话摘要双重机制：
 * 1. 维护一个消息窗口（windowSize），只保留最近 N 条消息在内存中
 * 2. 当消息总数超过 windowSize + summaryThreshold 时，触发摘要
 * 3. 将滑出窗口的旧消息压缩为摘要，通过 ConversationSummaryManager 存储
 * 4. 摘要可在后续对话中作为上下文注入
 *
 * @author liupengtao
 * @date 2026/4/17
 */
@Slf4j
public class SummarizingChatMemory implements ChatMemory {

    private final ChatMemory delegate;
    private final ConversationSummaryManager summaryManager;
    private final ConversationSummaryProperties properties;
    private final RedissonClient redissonClient;
    private final TaskExecutor taskExecutor;

    private static final String LOCK_KEY_PREFIX = "chat:summary:lock:";

    public SummarizingChatMemory(ChatMemory delegate,
                                  ConversationSummaryManager summaryManager,
                                  ConversationSummaryProperties properties,
                                  RedissonClient redissonClient,
                                  TaskExecutor taskExecutor) {
        this.delegate = delegate;
        this.summaryManager = summaryManager;
        this.properties = properties;
        this.redissonClient = redissonClient;
        this.taskExecutor = taskExecutor;
    }

    @Override
    public void add(String conversationId, Message message) {
        delegate.add(conversationId, message);

        // 添加消息后检查是否需要触发摘要
        checkAndTriggerSummary(conversationId);
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        delegate.add(conversationId, messages);

        // 添加消息后检查是否需要触发摘要
        checkAndTriggerSummary(conversationId);
    }

    @Override
    public List<Message> get(String conversationId) {
        return delegate.get(conversationId);
    }

    @Override
    public void clear(String conversationId) {
        String lockKey = LOCK_KEY_PREFIX + conversationId;
        RLock lock = redissonClient.getLock(lockKey);
        try {
            boolean locked = lock.tryLock(5, 30, TimeUnit.SECONDS);
            if (!locked) {
                log.warn("无法获取会话锁，跳过本次清除 [conversationId={}]", conversationId);
                return;
            }
            try {
                delegate.clear(conversationId);
                // 同时清除摘要
                summaryManager.deleteSummary(conversationId);
                log.info("会话记忆和摘要已清除 [conversationId={}]", conversationId);
            } finally {
                lock.unlock();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("获取会话锁被中断 [conversationId={}]: {}", conversationId, e.getMessage(), e);
        }
    }

    /**
     * 检查并触发摘要逻辑（异步执行）
     *
     * @param conversationId 会话ID
     */
    private void checkAndTriggerSummary(String conversationId) {
        if (!properties.isEnabled()) {
            return;
        }
        taskExecutor.execute(() -> doCheckAndTriggerSummary(conversationId));
    }

    /**
     * 实际执行摘要逻辑：加锁 + 摘要 + 失败降级
     * <p>
     * 当消息数超过窗口大小时，将超出的旧消息压缩为摘要
     *
     * @param conversationId 会话ID
     */
    private void doCheckAndTriggerSummary(String conversationId) {
        String lockKey = LOCK_KEY_PREFIX + conversationId;
        RLock lock = redissonClient.getLock(lockKey);

        try {
            boolean locked = lock.tryLock(5, 30, TimeUnit.SECONDS);
            if (!locked) {
                log.warn("无法获取会话锁，跳过本次摘要 [conversationId={}]", conversationId);
                return;
            }
            try {
                List<Message> messages = delegate.get(conversationId);
                if (messages.isEmpty()) {
                    return;
                }

                int windowSize = properties.getWindowSize();
                int summaryThreshold = properties.getSummaryThreshold();
                int summaryBatchSize = properties.getSummaryBatchSize();

                // 当消息数超过窗口大小 + 阈值时，触发摘要
                int triggerThreshold = windowSize + summaryThreshold;

                if (messages.size() > triggerThreshold) {
                    // 计算需要压缩的消息数：保留 windowSize 条，其余压缩
                    int messagesToSummarize = messages.size() - windowSize;
                    // 每次最多压缩 summaryBatchSize 条，避免一次性压缩过多
                    int batchSize = Math.min(messagesToSummarize, summaryBatchSize);

                    // 提取最老的 batchSize 条消息进行压缩
                    List<Message> oldMessages = messages.subList(0, batchSize);
                    List<String> messageTexts = convertMessagesToTexts(oldMessages);

                    log.info("触发对话摘要 [conversationId={}], 消息总数={}, 窗口大小={}, 待压缩消息数={}",
                            conversationId, messages.size(), windowSize, batchSize);

                    // 更新摘要，只有成功时才移除旧消息
                    boolean summarySuccess = summaryManager.updateSummary(conversationId, messageTexts);

                    if (summarySuccess) {
                        // 从内存中移除已压缩的消息
                        removeMessagesFromMemory(conversationId, oldMessages);
                        log.info("对话摘要完成，已压缩 {} 条消息 [conversationId={}]", batchSize, conversationId);
                    } else {
                        log.warn("摘要更新失败，保留旧消息不删除 [conversationId={}]", conversationId);
                    }
                }
            } finally {
                lock.unlock();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("获取会话锁被中断 [conversationId={}]: {}", conversationId, e.getMessage(), e);
        } catch (Exception e) {
            log.error("检查并触发摘要时发生错误 [conversationId={}]: {}", conversationId, e.getMessage(), e);
        }
    }

    /**
     * 将消息列表转换为文本列表
     *
     * @param messages 消息列表
     * @return 文本列表
     */
    private List<String> convertMessagesToTexts(List<Message> messages) {
        return messages.stream()
                .map(this::formatMessage)
                .collect(Collectors.toList());
    }

    /**
     * 格式化消息为文本
     *
     * @param message 消息
     * @return 格式化后的文本
     */
    private String formatMessage(Message message) {
        String role;
        if (message instanceof UserMessage) {
            role = "用户";
        } else if (message instanceof AssistantMessage) {
            role = "助手";
        } else {
            role = "系统";
        }
        return role + ": " + message.getText();
    }

    /**
     * 从内存中移除指定消息
     * <p>
     * 由于 ChatMemory 接口没有提供删除单条消息的方法，
     * 我们需要清空后重新添加保留的消息
     *
     * @param conversationId 会话ID
     * @param messagesToRemove 需要移除的消息列表
     */
    private void removeMessagesFromMemory(String conversationId, List<Message> messagesToRemove) {
        try {
            List<Message> allMessages = new ArrayList<>(delegate.get(conversationId));

            // 移除旧消息
            allMessages.removeAll(messagesToRemove);

            // 清空并重新添加保留的消息
            delegate.clear(conversationId);
            if (!allMessages.isEmpty()) {
                delegate.add(conversationId, allMessages);
            }

            log.debug("已从内存中移除 {} 条消息 [conversationId={}]", messagesToRemove.size(), conversationId);
        } catch (Exception e) {
            log.error("从内存中移除消息失败 [conversationId={}]: {}", conversationId, e.getMessage(), e);
        }
    }
}
