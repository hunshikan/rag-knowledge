package com.rag.document.client.dto.clientobject;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文档分页列表客户端对象
 *
 * @author liupengtao
 * @date 2026/4/16
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "文档分页列表项")
public class DocumentPageCO {

    @Schema(description = "文档ID", example = "doc_abc123")
    private String documentId;

    @Schema(description = "文档标题", example = "产品使用手册")
    private String title;

    @Schema(description = "文档格式", example = "markdown")
    private String format;

    @Schema(description = "切片数量", example = "5")
    private Integer chunkCount;

    @Schema(description = "内容长度", example = "10240")
    private Integer contentLength;

    @Schema(description = "处理状态", example = "success")
    private String status;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
