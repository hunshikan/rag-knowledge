package com.rag.document.client.dto.clientobject;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文档导入客户端对象
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "文档导入响应")
public class DocumentImportCO {

    @Schema(description = "文档ID", example = "doc_abc123")
    private String documentId;

    @Schema(description = "切片数量", example = "5")
    private Integer chunks;

    @Schema(description = "处理状态", example = "success")
    private String status;
}
