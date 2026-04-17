package com.rag.chat.app.executor.query;

import com.rag.chat.client.dto.clientobject.ChatHistoryCO;
import com.rag.chat.client.dto.query.ChatHistoryQry;
import com.rag.chat.infrastructure.convertor.ChatConvertor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 聊天历史查询执行器
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatHistoryQryExe {

    private final ChatMemory chatMemory;
    private final ChatConvertor chatConvertor;

    /**
     * 查询指定会话的聊天历史
     *
     * @param qry 查询对象
     * @return 聊天历史响应
     */
    public ChatHistoryCO execute(ChatHistoryQry qry) {
        String sessionId = qry.getSessionId();
        log.info("查询聊天历史, sessionId={}", sessionId);

        List<Message> messages = chatMemory.get(sessionId);
        List<ChatHistoryCO.MessageItem> messageItems = messages.stream()
                .map(chatConvertor::toMessageItem)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        log.info("查询到 {} 条聊天记录, sessionId={}", messageItems.size(), sessionId);

        return ChatHistoryCO.builder()
                .sessionId(sessionId)
                .messages(messageItems)
                .build();
    }
}
