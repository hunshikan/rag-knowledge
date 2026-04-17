package com.rag.chat.client.dto.clientobject;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 聊天历史响应客户端对象
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "聊天历史响应")
public class ChatHistoryCO {

    @Schema(description = "会话ID")
    private String sessionId;

    @Schema(description = "消息列表")
    private List<MessageItem> messages;

    /**
     * 消息条目
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "消息条目")
    public static class MessageItem {

        @Schema(description = "角色：user / assistant", example = "user")
        private String role;

        @Schema(description = "消息内容")
        private String content;
    }
}
