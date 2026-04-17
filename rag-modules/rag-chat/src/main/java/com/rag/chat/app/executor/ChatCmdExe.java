package com.rag.chat.app.executor;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.rag.chat.client.dto.command.ChatCmd;
import com.rag.rag.client.api.RagServiceApi;
import com.rag.utils.JacksonUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 对话命令执行器
 * 核心 RAG 流式对话流程
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatCmdExe {

    private final RagServiceApi ragService;

    /**
     * 执行对话命令，返回 SSE 流式响应
     *
     * @param cmd 对话命令
     * @return SSE 格式的流式响应
     */
    public Flux<String> execute(ChatCmd cmd) {
        // 1. 若 sessionId 为空，生成新的 UUID
        String sessionId = cmd.getSessionId();
        if (StrUtil.isBlank(sessionId)) {
            sessionId = IdUtil.simpleUUID();
            log.info("生成新会话ID: {}", sessionId);
        }

        final String finalSessionId = sessionId;
        String question = cmd.getQuestion();
        log.info("开始处理对话命令, sessionId={}, question={}", finalSessionId, question);

        // 2. 混合检索相关文档（向量 + 关键词 + RRF 融合）
        List<Document> documents = ragService.hybridRetrieve(question);
        log.info("检索到 {} 条相关文档", documents.size());

        // 3. 构建 SSE 流式响应
        // 先发送 meta 信息，再发送内容流，最后发送 done
        String metaJson = "{\"sessionId\":\"" + finalSessionId + "\",\"type\":\"meta\"}";
        String doneJson = "{\"type\":\"done\"}";

        return Flux.just(metaJson)
                .concatWith(
                    ragService.chatWithContext(finalSessionId, question, documents)
                        .mapNotNull(token -> JacksonUtil.toJson(Map.of("content", token, "type", "content")))
                )
                .concatWith(Flux.just(doneJson))
                .onErrorResume(e -> {
                    log.error("对话流式处理异常, sessionId={}", finalSessionId, e);
                    return Flux.just("{\"type\":\"error\",\"message\":\"服务异常，请稍后重试\"}");
                });
    }
}
