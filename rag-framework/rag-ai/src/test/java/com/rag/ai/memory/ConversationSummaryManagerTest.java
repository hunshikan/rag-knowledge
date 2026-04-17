package com.rag.ai.memory;

import com.rag.redis.utils.RedisUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ConversationSummaryManager 对话摘要管理器单元测试
 *
 * @author liupengtao
 * @date 2026/4/17
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ConversationSummaryManager - 对话摘要管理器测试")
class ConversationSummaryManagerTest {

    @Mock
    private ChatModel chatModel;

    private ConversationSummaryProperties properties;

    private ConversationSummaryManager summaryManager;

    private static final String SESSION_ID = "test-session-001";

    @BeforeEach
    void setUp() {
        properties = new ConversationSummaryProperties();
        properties.setEnabled(true);
        properties.setMaxSummaryTokens(500);

        summaryManager = new ConversationSummaryManager(chatModel, properties);

        // 注入 prompt 模板资源
        String promptTemplate = "请压缩以下对话：\n{existing_summary}\n{messages}\n摘要：";
        Resource resource = new ByteArrayResource(promptTemplate.getBytes());
        ReflectionTestUtils.setField(summaryManager, "summaryPromptResource", resource);
    }

    // ==================== updateSummary 测试 ====================

    @Test
    @DisplayName("LLM 调用成功时返回 true")
    void shouldReturnTrue_whenLlmCallSucceeds() {
        try (MockedStatic<RedisUtils> redisUtilsMock = mockStatic(RedisUtils.class)) {
            // given
            redisUtilsMock.when(() -> RedisUtils.getCacheObject(anyString())).thenReturn(null);

            ChatResponse chatResponse = mock(ChatResponse.class);
            Generation generation = mock(Generation.class);
            AssistantMessage assistantMessage = new AssistantMessage("这是生成的摘要内容");

            when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);
            when(chatResponse.getResult()).thenReturn(generation);
            when(generation.getOutput()).thenReturn(assistantMessage);

            // when
            boolean result = summaryManager.updateSummary(SESSION_ID, List.of("用户: 你好", "助手: 你好！"));

            // then
            assertTrue(result);
            redisUtilsMock.verify(() -> RedisUtils.setCacheObject(
                    eq("chat:summary:" + SESSION_ID), anyString()));
        }
    }

    @Test
    @DisplayName("LLM 调用异常时返回 false")
    void shouldReturnFalse_whenLlmCallThrowsException() {
        try (MockedStatic<RedisUtils> redisUtilsMock = mockStatic(RedisUtils.class)) {
            // given
            redisUtilsMock.when(() -> RedisUtils.getCacheObject(anyString())).thenReturn(null);
            when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("LLM 服务不可用"));

            // when
            boolean result = summaryManager.updateSummary(SESSION_ID, List.of("用户: 你好"));

            // then
            assertFalse(result);
            // 异常时不应写入 Redis
            redisUtilsMock.verify(() -> RedisUtils.setCacheObject(anyString(), anyString()), never());
        }
    }

    @Test
    @DisplayName("摘要截断逻辑 - 超长摘要被截断到 maxSummaryTokens 对应字符数")
    void shouldTruncateSummary_whenExceedsMaxTokens() {
        try (MockedStatic<RedisUtils> redisUtilsMock = mockStatic(RedisUtils.class)) {
            // given: maxSummaryTokens=500, maxChars = 500 * 1.5 = 750
            properties.setMaxSummaryTokens(100); // maxChars = 150
            redisUtilsMock.when(() -> RedisUtils.getCacheObject(anyString())).thenReturn(null);

            // 生成一个超过 150 字符的摘要
            String longSummary = "摘".repeat(200);
            ChatResponse chatResponse = mock(ChatResponse.class);
            Generation generation = mock(Generation.class);
            AssistantMessage assistantMessage = new AssistantMessage(longSummary);

            when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);
            when(chatResponse.getResult()).thenReturn(generation);
            when(generation.getOutput()).thenReturn(assistantMessage);

            // when
            boolean result = summaryManager.updateSummary(SESSION_ID, List.of("用户: 测试"));

            // then: 摘要应被截断到 150 字符
            assertTrue(result);
            redisUtilsMock.verify(() -> RedisUtils.setCacheObject(eq("chat:summary:" + SESSION_ID), argThat(
                    (String s) -> s.length() == 150
            )));
        }
    }

    @Test
    @DisplayName("功能未启用时返回 false")
    void shouldReturnFalse_whenDisabled() {
        // given
        properties.setEnabled(false);

        // when
        boolean result = summaryManager.updateSummary(SESSION_ID, List.of("消息"));

        // then
        assertFalse(result);
        verifyNoInteractions(chatModel);
    }

    @Test
    @DisplayName("消息列表为空时返回 false")
    void shouldReturnFalse_whenMessagesEmpty() {
        // when
        boolean result = summaryManager.updateSummary(SESSION_ID, List.of());

        // then
        assertFalse(result);
        verifyNoInteractions(chatModel);
    }

    @Test
    @DisplayName("消息列表为 null 时返回 false")
    void shouldReturnFalse_whenMessagesNull() {
        // when
        boolean result = summaryManager.updateSummary(SESSION_ID, null);

        // then
        assertFalse(result);
        verifyNoInteractions(chatModel);
    }

    // ==================== getSummary 测试 ====================

    @Test
    @DisplayName("获取摘要 - 正常返回缓存中的摘要")
    void shouldReturnSummary_whenExistsInCache() {
        try (MockedStatic<RedisUtils> redisUtilsMock = mockStatic(RedisUtils.class)) {
            // given
            redisUtilsMock.when(() -> RedisUtils.getCacheObject("chat:summary:" + SESSION_ID))
                    .thenReturn("已有的摘要内容");

            // when
            String summary = summaryManager.getSummary(SESSION_ID);

            // then
            assertEquals("已有的摘要内容", summary);
        }
    }

    @Test
    @DisplayName("获取摘要 - 缓存不存在时返回空字符串")
    void shouldReturnEmpty_whenSummaryNotInCache() {
        try (MockedStatic<RedisUtils> redisUtilsMock = mockStatic(RedisUtils.class)) {
            // given
            redisUtilsMock.when(() -> RedisUtils.getCacheObject("chat:summary:" + SESSION_ID))
                    .thenReturn(null);

            // when
            String summary = summaryManager.getSummary(SESSION_ID);

            // then
            assertEquals("", summary);
        }
    }

    @Test
    @DisplayName("获取摘要 - 功能未启用时返回空字符串")
    void shouldReturnEmpty_whenDisabled() {
        // given
        properties.setEnabled(false);

        // when
        String summary = summaryManager.getSummary(SESSION_ID);

        // then
        assertEquals("", summary);
    }

    // ==================== deleteSummary 测试 ====================

    @Test
    @DisplayName("删除摘要 - 调用 RedisUtils 删除")
    void shouldDeleteSummaryFromRedis() {
        try (MockedStatic<RedisUtils> redisUtilsMock = mockStatic(RedisUtils.class)) {
            // when
            summaryManager.deleteSummary(SESSION_ID);

            // then
            redisUtilsMock.verify(() -> RedisUtils.deleteObject("chat:summary:" + SESSION_ID));
        }
    }
}
