package com.rag.document.client.dto.command;

import com.rag.dto.Command;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 文档更新命令对象
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "文档更新请求")
public class DocumentUpdateCmd extends Command {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 文档ID（从 Controller 路径参数传入） */
    @Schema(hidden = true)
    private String documentId;

    /** 文档标题 */
    @Schema(description = "文档标题")
    private String title;

    /** 文档内容 */
    @Schema(description = "文档内容")
    private String content;

    /** 文档格式：markdown / txt */
    @Pattern(regexp = "^(markdown|txt)$", message = "格式仅支持 markdown 或 txt")
    @Schema(description = "文档格式", allowableValues = {"markdown", "txt"})
    private String format;
}
