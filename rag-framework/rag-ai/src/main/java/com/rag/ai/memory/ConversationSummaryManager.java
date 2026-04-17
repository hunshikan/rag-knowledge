package com.rag.ai.memory;

import com.rag.redis.utils.RedisUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 对话摘要管理器
 * <p>
 * 管理对话摘要的生成、缓存和检索。核心逻辑：
 * 1. 当对话消息数超过窗口阈值时，将超出窗口的旧消息用 LLM 压缩为摘要
 * 2. 摘要存储在 Redis 中，key 格式为 chat:summary:{sessionId}
 * 3. 每次触发摘要时，将新滑出窗口的消息追加到已有摘要中重新压缩
 * 4. 提供方法返回指定 session 的摘要文本
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Component
@Slf4j
public class ConversationSummaryManager {

    private static final String SUMMARY_KEY_PREFIX = "chat:summary:";

    private final ChatModel chatModel;
    private final ConversationSummaryProperties properties;

    @Value("classpath:prompts/conversation_summary.txt")
    private Resource summaryPromptResource;

    public ConversationSummaryManager(ChatModel chatModel, ConversationSummaryProperties properties) {
        this.chatModel = chatModel;
        this.properties = properties;
    }

    /**
     * 获取指定会话的摘要
     *
     * @param sessionId 会话ID
     * @return 摘要文本，如果不存在或未启用则返回空字符串
     */
    public String getSummary(String sessionId) {
        if (!properties.isEnabled()) {
            return "";
        }
        try {
            String summary = RedisUtils.getCacheObject(SUMMARY_KEY_PREFIX + sessionId);
            return summary != null ? summary : "";
        } catch (Exception e) {
            log.warn("获取会话摘要失败 [sessionId={}]: {}", sessionId, e.getMessage());
            return "";
        }
    }

    /**
     * 更新摘要：将消息列表压缩为摘要并存储
     * <p>
     * 调用时机：当消息数超过窗口大小时，传入需要被压缩的旧消息
     *
     * @param sessionId   会话ID
     * @param oldMessages 需要被压缩的旧消息列表
     */
    public boolean updateSummary(String sessionId, List<String> oldMessages) {
        if (!properties.isEnabled() || oldMessages == null || oldMessages.isEmpty()) {
            return false;
        }
        try {
            String existingSummary = getSummary(sessionId);
            String newSummary = generateSummary(existingSummary, oldMessages);
            RedisUtils.setCacheObject(SUMMARY_KEY_PREFIX + sessionId, newSummary);
            log.info("会话摘要已更新 [sessionId={}], 压缩 {} 条消息", sessionId, oldMessages.size());
            return true;
        } catch (Exception e) {
            log.error("更新会话摘要失败 [sessionId={}]: {}", sessionId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 删除指定会话的摘要
     *
     * @param sessionId 会话ID
     */
    public void deleteSummary(String sessionId) {
        try {
            RedisUtils.deleteObject(SUMMARY_KEY_PREFIX + sessionId);
            log.info("会话摘要已删除 [sessionId={}]", sessionId);
        } catch (Exception e) {
            log.warn("删除会话摘要失败 [sessionId={}]: {}", sessionId, e.getMessage());
        }
    }

    /**
     * 使用 LLM 生成/更新摘要
     *
     * @param existingSummary 已有摘要（可能为空）
     * @param newMessages     需要压缩的新消息
     * @return 生成的摘要文本
     */
    private String generateSummary(String existingSummary, List<String> newMessages) {
        try {
            String promptTemplate = loadPromptTemplate();
            String messagesText = String.join("\n", newMessages);

            // 根据是否有已有摘要构建不同的 prompt
            String existingSummarySection;
            if (existingSummary != null && !existingSummary.isEmpty()) {
                existingSummarySection = "已有摘要：" + existingSummary + "\n请在此基础上整合新对话内容。\n\n";
            } else {
                existingSummarySection = "";
            }

            String promptText = promptTemplate
                    .replace("{existing_summary}", existingSummarySection)
                    .replace("{messages}", messagesText);

            Prompt prompt = new Prompt(promptText);
            String summary = chatModel.call(prompt).getResult().getOutput().getText();

            // 截断到 maxSummaryTokens 对应的大致字符数（中文约1token≈1.5字符）
            int maxChars = (int) (properties.getMaxSummaryTokens() * 1.5);
            if (summary != null && summary.length() > maxChars) {
                summary = summary.substring(0, maxChars);
                log.debug("摘要已截断至 {} 字符", maxChars);
            }

            return summary != null ? summary : existingSummary;
        } catch (Exception e) {
            log.error("LLM 生成摘要失败，降级返回已有摘要: {}", e.getMessage(), e);
            return existingSummary != null ? existingSummary : "";
        }
    }

    /**
     * 加载 prompt 模板文件
     *
     * @return prompt 模板内容
     */
    private String loadPromptTemplate() {
        try {
            return summaryPromptResource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("加载Prompt模板失败 [file=prompts/conversation_summary.txt], 使用内置默认模板, error={}", e.getMessage());
            // 降级使用内置模板
            return """
                    请将以下对话历史压缩为简洁的摘要，保留关键信息和上下文。
                    摘要控制在 200 字以内，使用第三人称描述。
                    
                    {existing_summary}
                    需要压缩的新对话：
                    {messages}
                    
                    压缩后的摘要：
                    """;
        }
    }
}
