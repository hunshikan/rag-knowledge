package com.rag.chat.app.executor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Component;

/**
 * 清理会话命令执行器
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClearSessionCmdExe {

    private final ChatMemory chatMemory;

    /**
     * 清除指定会话的聊天记忆
     *
     * @param sessionId 会话ID
     */
    public void execute(String sessionId) {
        log.info("清除会话记忆, sessionId={}", sessionId);
        chatMemory.clear(sessionId);
        log.info("会话记忆已清除, sessionId={}", sessionId);
    }
}
