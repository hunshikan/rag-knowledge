package com.rag.document.client.dto.query;

import com.rag.dto.Query;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;

/**
 * 文档分页查询参数
 *
 * @author liupengtao
 * @date 2026/4/16
 */
@Data
@Schema(description = "文档分页查询参数")
public class DocumentPageQry extends Query {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "当前页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页条数", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "文档标题（模糊搜索）", example = "使用手册")
    private String title;

    @Schema(description = "文档格式筛选", example = "markdown")
    private String format;
}
