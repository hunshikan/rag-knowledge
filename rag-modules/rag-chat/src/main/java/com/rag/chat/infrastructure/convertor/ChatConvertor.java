package com.rag.chat.infrastructure.convertor;

import com.rag.chat.client.dto.clientobject.ChatHistoryCO;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

/**
 * 聊天对象转换器
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Component
public class ChatConvertor {

    /**
     * 将 Spring AI Message 转换为 ChatHistoryCO.MessageItem
     *
     * @param message Spring AI 消息
     * @return 消息条目，若消息类型不支持则返回 null
     */
    public ChatHistoryCO.MessageItem toMessageItem(Message message) {
        String role;
        if (message instanceof UserMessage) {
            role = "user";
        } else if (message instanceof AssistantMessage) {
            role = "assistant";
        } else {
            return null;
        }

        return ChatHistoryCO.MessageItem.builder()
                .role(role)
                .content(message.getText())
                .build();
    }
}
