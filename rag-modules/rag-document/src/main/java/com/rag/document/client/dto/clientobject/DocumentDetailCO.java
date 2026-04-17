package com.rag.document.client.dto.clientobject;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文档详情客户端对象（含内容）
 *
 * @author liupengtao
 * @date 2026/4/16
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "文档详情")
public class DocumentDetailCO {

    @Schema(description = "文档ID")
    private String documentId;

    @Schema(description = "文档标题")
    private String title;

    @Schema(description = "文档格式")
    private String format;

    @Schema(description = "切片数量")
    private Integer chunkCount;

    @Schema(description = "内容长度")
    private Integer contentLength;

    @Schema(description = "处理状态")
    private String status;

    @Schema(description = "文档原始内容")
    private String content;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
