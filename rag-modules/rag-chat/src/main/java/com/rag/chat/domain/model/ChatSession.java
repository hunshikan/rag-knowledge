package com.rag.chat.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 聊天会话聚合根（DDD Aggregate Root）
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatSession {

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 创建时间
     */
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * 消息计数
     */
    @Builder.Default
    private int messageCount = 0;

    /**
     * 消息列表
     */
    @Builder.Default
    private List<ChatMessage> messages = new ArrayList<>();

    /**
     * 添加消息
     */
    public void addMessage(ChatMessage message) {
        this.messages.add(message);
        this.messageCount++;
    }
}
