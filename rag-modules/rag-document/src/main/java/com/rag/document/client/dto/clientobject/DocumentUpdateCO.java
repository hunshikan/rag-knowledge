package com.rag.document.client.dto.clientobject;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文档更新客户端对象
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "文档更新响应")
public class DocumentUpdateCO {

    @Schema(description = "文档ID")
    private String documentId;

    @Schema(description = "文档标题")
    private String title;

    @Schema(description = "切片数量")
    private Integer chunkCount;

    @Schema(description = "处理状态")
    private String status;
}
