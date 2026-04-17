package com.rag.chat.client.dto.command;

import com.rag.dto.Command;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 对话命令对象
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Schema(description = "对话请求")
public class ChatCmd extends Command {

    /**
     * 会话ID（可选，为空时自动生成）
     */
    @Schema(description = "会话ID，为空则自动创建新会话", example = "550e8400-e29b-41d4-a716-446655440000")
    private String sessionId;

    /**
     * 用户提问内容
     */
    @NotBlank(message = "问题不能为空")
    @Schema(description = "用户问题", example = "什么是 RAG？", requiredMode = Schema.RequiredMode.REQUIRED)
    private String question;
}
