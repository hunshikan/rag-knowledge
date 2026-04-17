package com.rag.chat.domain.service;

import com.rag.chat.domain.model.ChatMessage;
import com.rag.chat.domain.model.ChatSession;
import com.rag.chat.domain.gateway.ChatSessionGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * 聊天领域服务（DDD Domain Service）
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatDomainService {

    private final ChatSessionGateway chatSessionGateway;

    /**
     * 创建或获取会话
     *
     * @param sessionId 会话ID，为空时自动生成
     * @return 会话对象
     */
    public ChatSession getOrCreateSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            sessionId = UUID.randomUUID().toString().replace("-", "");
            log.info("创建新会话, sessionId={}", sessionId);
        }
        final String finalSessionId = sessionId;
        return chatSessionGateway.findBySessionId(finalSessionId)
                .orElseGet(() -> {
                    ChatSession session = ChatSession.builder().sessionId(finalSessionId).build();
                    chatSessionGateway.save(session);
                    return session;
                });
    }

    /**
     * 记录用户消息
     */
    public void recordUserMessage(String sessionId, String content) {
        chatSessionGateway.findBySessionId(sessionId).ifPresent(session -> {
            session.addMessage(ChatMessage.builder()
                    .role("user")
                    .content(content)
                    .build());
            chatSessionGateway.save(session);
        });
    }

    /**
     * 记录助手消息
     */
    public void recordAssistantMessage(String sessionId, String content) {
        chatSessionGateway.findBySessionId(sessionId).ifPresent(session -> {
            session.addMessage(ChatMessage.builder()
                    .role("assistant")
                    .content(content)
                    .build());
            chatSessionGateway.save(session);
        });
    }

    /**
     * 移除会话
     */
    public void removeSession(String sessionId) {
        chatSessionGateway.deleteBySessionId(sessionId);
        log.info("已移除会话, sessionId={}", sessionId);
    }
}
