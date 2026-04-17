package com.rag.chat.domain.gateway;

import com.rag.chat.domain.model.ChatSession;

import java.util.Optional;

/**
 * 会话网关接口（COLA Gateway）
 *
 * @author liupengtao
 * @date 2026-04-14
 */
public interface ChatSessionGateway {

    void save(ChatSession session);

    Optional<ChatSession> findBySessionId(String sessionId);

    void deleteBySessionId(String sessionId);

    boolean exists(String sessionId);
}
