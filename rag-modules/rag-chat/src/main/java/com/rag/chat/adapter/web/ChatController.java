package com.rag.chat.adapter.web;

import com.rag.chat.client.api.ChatServiceI;
import com.rag.chat.client.dto.clientobject.ChatHistoryCO;
import com.rag.chat.client.dto.command.ChatCmd;
import com.rag.dto.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * 对话控制器
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
@Tag(name = "智能对话", description = "RAG 增强的智能对话接口")
public class ChatController {

    private final ChatServiceI chatService;

    /**
     * 流式对话（SSE）
     *
     * @param cmd 对话请求
     * @return SSE 流式响应
     */
    @Operation(summary = "发起对话", description = "基于 RAG 检索增强的流式对话，支持多轮上下文")
    @PostMapping(value = "/completions", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatCompletions(@RequestBody @Valid ChatCmd cmd) {
        log.info("收到对话请求, sessionId={}, question={}", cmd.getSessionId(), cmd.getQuestion());
        return chatService.streamChat(cmd)
                .doOnNext(chunk -> log.debug("发送数据块: {}", chunk))
                .doOnComplete(() -> log.info("流式对话完成, userId={}", 1L))
                .doOnError(error -> log.error("流式对话失败", error));
    }

    /**
     * 获取聊天历史
     *
     * @param sessionId 会话ID
     * @return 聊天历史
     */
    @Operation(summary = "查看会话历史", description = "获取指定会话的完整对话记录")
    @GetMapping("/history/{sessionId}")
    public Result<ChatHistoryCO> getChatHistory(@Parameter(description = "会话ID") @PathVariable String sessionId) {
        log.info("查询聊天历史, sessionId={}", sessionId);
        ChatHistoryCO history = chatService.getHistory(sessionId);
        return Result.ok(history);
    }

    /**
     * 清除会话
     *
     * @param sessionId 会话ID
     * @return 操作结果
     */
    @Operation(summary = "清理会话", description = "清除指定会话的历史记录和上下文")
    @DeleteMapping("/session/{sessionId}")
    public Result<String> clearSession(@Parameter(description = "会话ID") @PathVariable String sessionId) {
        log.info("清除会话, sessionId={}", sessionId);
        chatService.clearSession(sessionId);
        return Result.ok("会话已清除");
    }
}
