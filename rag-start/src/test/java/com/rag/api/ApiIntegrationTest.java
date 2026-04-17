package com.rag.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.chat.client.dto.clientobject.ChatHistoryCO;
import com.rag.chat.client.dto.command.ChatCmd;
import com.rag.chat.client.api.ChatServiceI;
import com.rag.document.app.executor.DocumentImportCmdExe;
import com.rag.document.client.dto.clientobject.DocumentImportCO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * API 集成测试
 * 使用 SpringBootTest + MockMvc 测试 HTTP 接口
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("API 集成测试")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * Mock 外部依赖，避免连接 Redis / DashScope
     */
    @MockitoBean
    private VectorStore vectorStore;

    @MockitoBean
    private ChatModel chatModel;

    @MockitoBean
    private ChatServiceI chatService;

    @MockitoBean
    private DocumentImportCmdExe documentImportCmdExe;

    // ==================== POST /api/v1/document/import ====================

    @Test
    @DisplayName("POST /api/v1/document/import - 文档导入成功")
    void testDocumentImport() throws Exception {
        // given
        DocumentImportCO mockResponse = DocumentImportCO.builder()
                .documentId("abc123def456")
                .chunks(5)
                .status("success")
                .build();
        when(documentImportCmdExe.execute(any())).thenReturn(mockResponse);

        String requestBody = """
                {
                    "content": "这是一段用于测试的文档内容，包含RAG相关知识。",
                    "title": "RAG测试文档",
                    "format": "markdown"
                }
                """;

        // when & then
        mockMvc.perform(post("/api/v1/document/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.documentId").value("abc123def456"))
                .andExpect(jsonPath("$.data.chunks").value(5))
                .andExpect(jsonPath("$.data.status").value("success"));

        verify(documentImportCmdExe, times(1)).execute(any());
    }

    @Test
    @DisplayName("POST /api/v1/document/import - 缺少 content 字段返回校验错误")
    void testDocumentImportMissingContent() throws Exception {
        String requestBody = """
                {
                    "title": "无内容文档",
                    "format": "txt"
                }
                """;

        mockMvc.perform(post("/api/v1/document/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().is4xxClientError());
    }

    // ==================== POST /api/v1/chat/completions ====================

    @Test
    @DisplayName("POST /api/v1/chat/completions - SSE 流式对话请求")
    void testChatCompletions() throws Exception {
        // given
        when(chatService.streamChat(any(ChatCmd.class)))
                .thenReturn(Flux.just(
                        "{\"sessionId\":\"sess001\",\"type\":\"meta\"}",
                        "{\"content\":\"你好\",\"type\":\"content\"}",
                        "{\"type\":\"done\"}"
                ));

        String requestBody = """
                {
                    "sessionId": "sess001",
                    "question": "什么是RAG？"
                }
                """;

        // when & then
        mockMvc.perform(post("/api/v1/chat/completions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        verify(chatService).streamChat(any(ChatCmd.class));
    }

    @Test
    @DisplayName("POST /api/v1/chat/completions - 缺少 question 字段返回校验错误")
    void testChatCompletionsMissingQuestion() throws Exception {
        String requestBody = """
                {
                    "sessionId": "sess001"
                }
                """;

        mockMvc.perform(post("/api/v1/chat/completions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().is4xxClientError());
    }

    // ==================== GET /api/v1/chat/history/{sessionId} ====================

    @Test
    @DisplayName("GET /api/v1/chat/history/{sessionId} - 查询聊天历史")
    void testGetChatHistory() throws Exception {
        // given
        ChatHistoryCO mockHistory = ChatHistoryCO.builder()
                .sessionId("session-abc")
                .messages(List.of(
                        ChatHistoryCO.MessageItem.builder()
                                .role("user")
                                .content("你好")
                                .build(),
                        ChatHistoryCO.MessageItem.builder()
                                .role("assistant")
                                .content("你好！有什么可以帮助你的？")
                                .build()
                ))
                .build();
        when(chatService.getHistory("session-abc")).thenReturn(mockHistory);

        // when & then
        mockMvc.perform(get("/api/v1/chat/history/session-abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.sessionId").value("session-abc"))
                .andExpect(jsonPath("$.data.messages").isArray())
                .andExpect(jsonPath("$.data.messages.length()").value(2))
                .andExpect(jsonPath("$.data.messages[0].role").value("user"))
                .andExpect(jsonPath("$.data.messages[0].content").value("你好"))
                .andExpect(jsonPath("$.data.messages[1].role").value("assistant"));

        verify(chatService).getHistory("session-abc");
    }

    // ==================== DELETE /api/v1/chat/session/{sessionId} ====================

    @Test
    @DisplayName("DELETE /api/v1/chat/session/{sessionId} - 清除会话")
    void testClearSession() throws Exception {
        // given
        doNothing().when(chatService).clearSession("session-to-clear");

        // when & then
        mockMvc.perform(delete("/api/v1/chat/session/session-to-clear"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("会话已清除"));

        verify(chatService).clearSession("session-to-clear");
    }
}
