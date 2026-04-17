package com.rag.ai.memory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * SummarizingChatMemory 对话摘要核心逻辑单元测试
 *
 * @author liupengtao
 * @date 2026/4/17
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SummarizingChatMemory - 对话摘要核心逻辑测试")
class SummarizingChatMemoryTest {

    @Mock
    private ChatMemory delegate;

    @Mock
    private ConversationSummaryManager summaryManager;

    @Mock
    private RedissonClient redissonClient;

    @Mock
    private RLock rLock;

    private ConversationSummaryProperties properties;

    /** 使用 SyncTaskExecutor 使异步变同步，方便断言 */
    private final TaskExecutor taskExecutor = new SyncTaskExecutor();

    private SummarizingChatMemory summarizingChatMemory;

    private static final String CONVERSATION_ID = "test-session-001";

    @BeforeEach
    void setUp() throws Exception {
        properties = new ConversationSummaryProperties();
        properties.setEnabled(true);
        properties.setWindowSize(10);
        properties.setSummaryThreshold(4);
        properties.setSummaryBatchSize(4);

        // mock Redisson 锁：默认获取锁成功
        lenient().when(redissonClient.getLock(anyString())).thenReturn(rLock);
        lenient().when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);

        summarizingChatMemory = new SummarizingChatMemory(
                delegate, summaryManager, properties, redissonClient, taskExecutor);
    }

    // ==================== A. 摘要触发阈值测试 ====================

    @Test
    @DisplayName("消息数 <= windowSize + summaryThreshold 时，不触发摘要")
    void shouldNotTriggerSummary_whenMessageCountBelowThreshold() {
        // given: windowSize=10, summaryThreshold=4, 触发阈值=14
        // 构造恰好14条消息（等于阈值，不应触发）
        List<Message> messages = buildMessages(14);
        when(delegate.get(CONVERSATION_ID)).thenReturn(messages);

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("新消息"));

        // then: 不应调用 summaryManager.updateSummary
        verify(summaryManager, never()).updateSummary(anyString(), anyList());
    }

    @Test
    @DisplayName("消息数 > windowSize + summaryThreshold 时，触发摘要")
    void shouldTriggerSummary_whenMessageCountExceedsThreshold() {
        // given: 触发阈值=14，构造15条消息（超过阈值）
        List<Message> messages = buildMessages(15);
        when(delegate.get(CONVERSATION_ID)).thenReturn(messages);
        when(summaryManager.updateSummary(anyString(), anyList())).thenReturn(true);

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("新消息"));

        // then: 应触发摘要
        verify(summaryManager).updateSummary(eq(CONVERSATION_ID), anyList());
    }

    @Test
    @DisplayName("摘要功能未启用时，不触发摘要")
    void shouldNotTriggerSummary_whenDisabled() {
        // given
        properties.setEnabled(false);
        List<Message> messages = buildMessages(20);

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("新消息"));

        // then: 即使消息数超阈值，也不应触发摘要（不会获取锁和消息）
        verify(summaryManager, never()).updateSummary(anyString(), anyList());
        verify(delegate, never()).get(anyString());
    }

    // ==================== B. 摘要批处理大小测试 ====================

    @Test
    @DisplayName("待压缩消息数 >= summaryBatchSize 时，按 summaryBatchSize 批量压缩")
    @SuppressWarnings("unchecked")
    void shouldLimitBatchSize_whenMessagesToSummarizeExceedsBatchSize() {
        // given: windowSize=10, summaryBatchSize=4, 构造20条消息
        // 需压缩 = 20 - 10 = 10 条, 但每次最多压缩 4 条
        List<Message> messages = buildMessages(20);
        when(delegate.get(CONVERSATION_ID)).thenReturn(messages);
        when(summaryManager.updateSummary(anyString(), anyList())).thenReturn(true);

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("新消息"));

        // then: 传入 summaryManager 的消息数应为 summaryBatchSize=4
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(summaryManager).updateSummary(eq(CONVERSATION_ID), captor.capture());
        assertEquals(4, captor.getValue().size());
    }

    @Test
    @DisplayName("待压缩消息数 < summaryBatchSize 时，按实际数量压缩")
    @SuppressWarnings("unchecked")
    void shouldUseActualCount_whenMessagesToSummarizeLessThanBatchSize() {
        // given: windowSize=10, summaryBatchSize=4, 构造12条消息
        // 需压缩 = 12 - 10 = 2 条 < summaryBatchSize(4)
        // 但触发阈值 = 10 + 4 = 14，12条不会触发
        // 改为：windowSize=10, summaryThreshold=1, summaryBatchSize=4, 构造12条
        properties.setSummaryThreshold(1);
        List<Message> messages = buildMessages(12);
        when(delegate.get(CONVERSATION_ID)).thenReturn(messages);
        when(summaryManager.updateSummary(anyString(), anyList())).thenReturn(true);

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("新消息"));

        // then: 需压缩 = 12 - 10 = 2 条，小于 batchSize(4)，应按实际 2 条压缩
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(summaryManager).updateSummary(eq(CONVERSATION_ID), captor.capture());
        assertEquals(2, captor.getValue().size());
    }

    // ==================== C. 摘要失败降级测试 ====================

    @Test
    @DisplayName("摘要成功时，旧消息被正确删除")
    void shouldRemoveOldMessages_whenSummarySucceeds() {
        // given
        List<Message> messages = buildMessages(15);
        when(delegate.get(CONVERSATION_ID)).thenReturn(new ArrayList<>(messages));
        when(summaryManager.updateSummary(anyString(), anyList())).thenReturn(true);

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("新消息"));

        // then: 摘要成功后，应调用 delegate.clear 和 delegate.add 来移除旧消息
        // removeMessagesFromMemory 内部会调用 delegate.get -> delegate.clear -> delegate.add
        verify(delegate, atLeast(2)).get(CONVERSATION_ID);
        verify(delegate).clear(CONVERSATION_ID);
        verify(delegate).add(eq(CONVERSATION_ID), anyList());
    }

    @Test
    @DisplayName("摘要失败时，旧消息不被删除")
    void shouldKeepOldMessages_whenSummaryFails() {
        // given
        List<Message> messages = buildMessages(15);
        when(delegate.get(CONVERSATION_ID)).thenReturn(messages);
        when(summaryManager.updateSummary(anyString(), anyList())).thenReturn(false);

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("新消息"));

        // then: 摘要失败，不应清除 delegate 中的消息
        // delegate.get 在 doCheckAndTriggerSummary 中被调用一次
        // 但 delegate.clear（removeMessagesFromMemory 中的清除）不应被调用
        verify(delegate, never()).clear(anyString());
    }

    // ==================== D. 清理会话测试 ====================

    @Test
    @DisplayName("clear 调用时，同时清理 delegate 和摘要")
    void shouldClearBothDelegateAndSummary() {
        // when
        summarizingChatMemory.clear(CONVERSATION_ID);

        // then
        verify(delegate).clear(CONVERSATION_ID);
        verify(summaryManager).deleteSummary(CONVERSATION_ID);
    }

    @Test
    @DisplayName("clear 获取锁失败时，不执行清理")
    void shouldNotClear_whenLockFails() throws Exception {
        // given
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(false);

        // when
        summarizingChatMemory.clear(CONVERSATION_ID);

        // then
        verify(delegate, never()).clear(anyString());
        verify(summaryManager, never()).deleteSummary(anyString());
    }

    // ==================== E. 异步执行验证 ====================

    @Test
    @DisplayName("checkAndTriggerSummary 通过 taskExecutor 异步提交")
    void shouldSubmitSummaryTaskViaTaskExecutor() {
        // given: 使用 mock TaskExecutor 来验证 execute 被调用
        TaskExecutor mockExecutor = mock(TaskExecutor.class);
        SummarizingChatMemory memoryWithMockExecutor = new SummarizingChatMemory(
                delegate, summaryManager, properties, redissonClient, mockExecutor);

        // when
        memoryWithMockExecutor.add(CONVERSATION_ID, new UserMessage("测试消息"));

        // then: 验证 taskExecutor.execute 被调用了一次（说明是异步提交）
        verify(mockExecutor).execute(any(Runnable.class));
    }

    @Test
    @DisplayName("使用 SyncTaskExecutor 时，摘要逻辑同步执行且断言可靠")
    void shouldExecuteSynchronously_withSyncTaskExecutor() {
        // given: 默认 setUp 中已使用 SyncTaskExecutor
        List<Message> messages = buildMessages(15);
        when(delegate.get(CONVERSATION_ID)).thenReturn(new ArrayList<>(messages));
        when(summaryManager.updateSummary(anyString(), anyList())).thenReturn(true);

        // when: add 返回时，摘要逻辑已同步完成
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("新消息"));

        // then: 由于是同步执行，此处断言一定在摘要完成之后
        verify(summaryManager).updateSummary(eq(CONVERSATION_ID), anyList());
        verify(delegate).clear(CONVERSATION_ID);
    }

    // ==================== F. 其他边界场景 ====================

    @Test
    @DisplayName("add 单条消息后触发摘要检查")
    void shouldTriggerCheck_afterAddSingleMessage() {
        // given
        List<Message> messages = buildMessages(15);
        when(delegate.get(CONVERSATION_ID)).thenReturn(new ArrayList<>(messages));
        when(summaryManager.updateSummary(anyString(), anyList())).thenReturn(true);

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("单条消息"));

        // then
        verify(delegate).add(CONVERSATION_ID, new UserMessage("单条消息"));
        verify(summaryManager).updateSummary(eq(CONVERSATION_ID), anyList());
    }

    @Test
    @DisplayName("add 批量消息后触发摘要检查")
    void shouldTriggerCheck_afterAddMultipleMessages() {
        // given
        List<Message> messages = buildMessages(15);
        when(delegate.get(CONVERSATION_ID)).thenReturn(new ArrayList<>(messages));
        when(summaryManager.updateSummary(anyString(), anyList())).thenReturn(true);
        List<Message> newMessages = List.of(new UserMessage("消息1"), new AssistantMessage("消息2"));

        // when
        summarizingChatMemory.add(CONVERSATION_ID, newMessages);

        // then
        verify(delegate).add(CONVERSATION_ID, newMessages);
        verify(summaryManager).updateSummary(eq(CONVERSATION_ID), anyList());
    }

    @Test
    @DisplayName("get 直接委托给 delegate")
    void shouldDelegateGet() {
        // given
        List<Message> expected = List.of(new UserMessage("hello"));
        when(delegate.get(CONVERSATION_ID)).thenReturn(expected);

        // when
        List<Message> result = summarizingChatMemory.get(CONVERSATION_ID);

        // then
        assertSame(expected, result);
        verify(delegate).get(CONVERSATION_ID);
    }

    @Test
    @DisplayName("消息列表为空时，不触发摘要")
    void shouldNotTriggerSummary_whenMessagesEmpty() {
        // given
        when(delegate.get(CONVERSATION_ID)).thenReturn(List.of());

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("消息"));

        // then
        verify(summaryManager, never()).updateSummary(anyString(), anyList());
    }

    @Test
    @DisplayName("获取摘要锁失败时，跳过本次摘要")
    void shouldSkipSummary_whenLockAcquisitionFails() throws Exception {
        // given
        when(rLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(false);
        List<Message> messages = buildMessages(15);

        // when
        summarizingChatMemory.add(CONVERSATION_ID, new UserMessage("消息"));

        // then: 获取锁失败，不应访问 delegate.get（在锁内）
        verify(delegate, never()).get(anyString());
        verify(summaryManager, never()).updateSummary(anyString(), anyList());
    }

    // ==================== 辅助方法 ====================

    /**
     * 构造指定数量的交替用户/助手消息列表
     */
    private List<Message> buildMessages(int count) {
        List<Message> messages = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (i % 2 == 0) {
                messages.add(new UserMessage("用户消息" + i));
            } else {
                messages.add(new AssistantMessage("助手回复" + i));
            }
        }
        return messages;
    }
}
