package com.rag.chat.client.dto.clientobject;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 对话响应客户端对象
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "对话响应")
public class ChatCompletionCO {

    @Schema(description = "会话ID", example = "550e8400-e29b-41d4-a716-446655440000")
    private String sessionId;

    @Schema(description = "回答内容")
    private String content;

    @Schema(description = "消息类型：meta / content / done", example = "content")
    private String type;
}
