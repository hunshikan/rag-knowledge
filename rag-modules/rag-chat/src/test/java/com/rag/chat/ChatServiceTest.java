package com.rag.chat;

import com.rag.chat.client.dto.command.ChatCmd;
import com.rag.rag.client.api.RagServiceApi;
import com.rag.chat.app.executor.ChatCmdExe;
import com.rag.chat.app.executor.ClearSessionCmdExe;
import com.rag.chat.app.executor.query.ChatHistoryQryExe;
import com.rag.chat.app.service.ChatServiceImpl;
import com.rag.chat.client.dto.clientobject.ChatHistoryCO;
import com.rag.chat.infrastructure.convertor.ChatConvertor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.document.Document;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 对话服务单元测试
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ChatService 对话流程测试")
class ChatServiceTest {

    @Mock
    private RagServiceApi ragService;

    @Mock
    private ChatMemory chatMemory;

    private ChatCmdExe chatCmdExe;
    private ChatHistoryQryExe chatHistoryQryExe;
    private ClearSessionCmdExe clearSessionCmdExe;
    private ChatServiceImpl chatService;

    @BeforeEach
    void setUp() {
        chatCmdExe = new ChatCmdExe(ragService);
        ChatConvertor chatConvertor = new ChatConvertor();
        chatHistoryQryExe = new ChatHistoryQryExe(chatMemory, chatConvertor);
        clearSessionCmdExe = new ClearSessionCmdExe(chatMemory);
        chatService = new ChatServiceImpl(chatCmdExe, chatHistoryQryExe, clearSessionCmdExe);
    }

    // ==================== streamChat 测试 ====================

    @Test
    @DisplayName("streamChat - 有 sessionId 时正常走 RAG 流式对话流程")
    void testStreamChatWithSessionId() {
        // given
        String sessionId = "session-001";
        String question = "什么是RAG？";
        Document doc = new Document("RAG是检索增强生成", Map.of("title", "RAG介绍"));

        when(ragService.hybridRetrieve(eq(question))).thenReturn(List.of(doc));
        when(ragService.chatWithContext(eq(sessionId), eq(question), anyList()))
                .thenReturn(Flux.just("RAG", "是", "检索增强生成"));

        ChatCmd cmd = new ChatCmd(sessionId, question);
        // when
        Flux<String> result = chatService.streamChat(cmd);

        // then
        StepVerifier.create(result)
                .expectNextMatches(s -> s.contains("meta"))       // 第一条是 meta 信息
                .expectNextMatches(s -> s.contains("RAG"))        // 内容流
                .expectNextMatches(s -> s.contains("是"))
                .expectNextMatches(s -> s.contains("检索增强生成"))
                .expectNextMatches(s -> s.contains("done"))       // 结束标记
                .verifyComplete();

        verify(ragService).hybridRetrieve(eq(question));
        verify(ragService).chatWithContext(eq(sessionId), eq(question), anyList());
    }

    @Test
    @DisplayName("streamChat - sessionId 为空时自动生成新 sessionId")
    void testStreamChatAutoGenerateSessionId() {
        // given
        String question = "测试问题";

        when(ragService.hybridRetrieve(eq(question))).thenReturn(List.of());
        when(ragService.chatWithContext(anyString(), eq(question), anyList()))
                .thenReturn(Flux.just("回答"));

        // when
        ChatCmd cmd = new ChatCmd(null, question);
        Flux<String> result = chatService.streamChat(cmd);

        // then
        StepVerifier.create(result)
                .expectNextMatches(s -> {
                    // meta 中应包含自动生成的 sessionId（32位十六进制）
                    return s.contains("meta") && s.contains("sessionId");
                })
                .expectNextMatches(s -> s.contains("回答"))
                .expectNextMatches(s -> s.contains("done"))
                .verifyComplete();

        // 验证传入 RagService 的 sessionId 不为空
        ArgumentCaptor<String> sessionIdCaptor = ArgumentCaptor.forClass(String.class);
        verify(ragService).chatWithContext(sessionIdCaptor.capture(), eq(question), anyList());
        String generatedSessionId = sessionIdCaptor.getValue();
        assertNotNull(generatedSessionId);
        assertEquals(32, generatedSessionId.length());
    }

    @Test
    @DisplayName("streamChat - sessionId 为空字符串时自动生成新 sessionId")
    void testStreamChatBlankSessionId() {
        // given
        String question = "问题";

        when(ragService.hybridRetrieve(eq(question))).thenReturn(List.of());
        when(ragService.chatWithContext(anyString(), eq(question), anyList()))
                .thenReturn(Flux.just("答案"));

        // when
        ChatCmd cmd = new ChatCmd("", question);
        Flux<String> result = chatService.streamChat(cmd);

        // then
        StepVerifier.create(result)
                .expectNextCount(3) // meta + content + done
                .verifyComplete();

        // 验证生成的 sessionId 不是空字符串
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(ragService).chatWithContext(captor.capture(), anyString(), anyList());
        assertFalse(captor.getValue().isBlank());
    }

    // ==================== getHistory 测试 ====================

    @Test
    @DisplayName("getHistory - 查询包含用户和助手消息的历史记录")
    void testGetHistory() {
        // given
        String sessionId = "session-history";
        List<Message> messages = List.of(
                new UserMessage("你好"),
                new AssistantMessage("你好！有什么可以帮助你的？")
        );
        when(chatMemory.get(sessionId)).thenReturn(messages);

        // when
        ChatHistoryCO response = chatService.getHistory(sessionId);

        // then
        assertNotNull(response);
        assertEquals(sessionId, response.getSessionId());
        assertEquals(2, response.getMessages().size());

        ChatHistoryCO.MessageItem userMsg = response.getMessages().get(0);
        assertEquals("user", userMsg.getRole());
        assertEquals("你好", userMsg.getContent());

        ChatHistoryCO.MessageItem assistantMsg = response.getMessages().get(1);
        assertEquals("assistant", assistantMsg.getRole());
        assertEquals("你好！有什么可以帮助你的？", assistantMsg.getContent());

        verify(chatMemory).get(sessionId);
    }

    @Test
    @DisplayName("getHistory - 空历史返回空消息列表")
    void testGetHistoryEmpty() {
        // given
        String sessionId = "empty-session";
        when(chatMemory.get(sessionId)).thenReturn(List.of());

        // when
        ChatHistoryCO response = chatService.getHistory(sessionId);

        // then
        assertNotNull(response);
        assertEquals(sessionId, response.getSessionId());
        assertTrue(response.getMessages().isEmpty());
    }

    // ==================== clearSession 测试 ====================

    @Test
    @DisplayName("clearSession - 清除指定会话的聊天记忆")
    void testClearSession() {
        // given
        String sessionId = "session-to-clear";

        // when
        chatService.clearSession(sessionId);

        // then
        verify(chatMemory, times(1)).clear(sessionId);
    }

    @Test
    @DisplayName("clearSession - 多次清除不同会话")
    void testClearMultipleSessions() {
        // when
        chatService.clearSession("session-1");
        chatService.clearSession("session-2");

        // then
        verify(chatMemory).clear("session-1");
        verify(chatMemory).clear("session-2");
    }
}
