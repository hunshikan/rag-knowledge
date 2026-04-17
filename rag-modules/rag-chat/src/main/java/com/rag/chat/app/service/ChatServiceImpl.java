package com.rag.chat.app.service;

import com.rag.chat.app.executor.ChatCmdExe;
import com.rag.chat.app.executor.ClearSessionCmdExe;
import com.rag.chat.app.executor.query.ChatHistoryQryExe;
import com.rag.chat.client.api.ChatServiceI;
import com.rag.chat.client.dto.clientobject.ChatHistoryCO;
import com.rag.chat.client.dto.command.ChatCmd;
import com.rag.chat.client.dto.query.ChatHistoryQry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

/**
 * 对话服务实现（应用服务层，协调 CmdExe 和 QryExe）
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatServiceI {

    private final ChatCmdExe chatCmdExe;
    private final ChatHistoryQryExe chatHistoryQryExe;
    private final ClearSessionCmdExe clearSessionCmdExe;

    @Override
    public Flux<String> streamChat(ChatCmd cmd) {
        return chatCmdExe.execute(cmd);
    }

    @Override
    public ChatHistoryCO getHistory(String sessionId) {
        return chatHistoryQryExe.execute(new ChatHistoryQry(sessionId));
    }

    @Override
    public void clearSession(String sessionId) {
        clearSessionCmdExe.execute(sessionId);
    }
}
