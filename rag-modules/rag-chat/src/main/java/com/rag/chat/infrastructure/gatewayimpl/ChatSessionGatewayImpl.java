package com.rag.chat.infrastructure.gatewayimpl;

import com.rag.chat.domain.gateway.ChatSessionGateway;
import com.rag.chat.domain.model.ChatSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 会话网关内存实现（Infrastructure Layer）
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Slf4j
@Repository
public class ChatSessionGatewayImpl implements ChatSessionGateway {

    private final ConcurrentHashMap<String, ChatSession> sessions = new ConcurrentHashMap<>();

    @Override
    public void save(ChatSession session) {
        sessions.put(session.getSessionId(), session);
        log.debug("保存会话, sessionId={}", session.getSessionId());
    }

    @Override
    public Optional<ChatSession> findBySessionId(String sessionId) {
        return Optional.ofNullable(sessions.get(sessionId));
    }

    @Override
    public void deleteBySessionId(String sessionId) {
        sessions.remove(sessionId);
        log.info("删除会话, sessionId={}", sessionId);
    }

    @Override
    public boolean exists(String sessionId) {
        return sessions.containsKey(sessionId);
    }
}
