package com.rag.document.client.dto.command;

import com.rag.dto.Command;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 文档导入命令对象
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "文档导入请求")
public class DocumentImportCmd extends Command {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 文档内容 */
    @NotBlank(message = "文档内容不能为空")
    @Schema(description = "文档内容", example = "# Spring AI 入门指南\n...", requiredMode = Schema.RequiredMode.REQUIRED)
    private String content;

    /** 文档标题 */
    @Schema(description = "文档标题", example = "Spring AI 入门指南")
    private String title;

    /** 文档格式：markdown / txt */
    @Pattern(regexp = "^(markdown|txt)$", message = "格式仅支持 markdown 或 txt")
    @Schema(description = "文档格式", example = "markdown", allowableValues = {"markdown", "txt"})
    private String format = "txt";
}
