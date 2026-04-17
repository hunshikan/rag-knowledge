package com.rag.document.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 文档切片值对象
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentChunk {

    /** 切片索引 */
    private Integer chunkIndex;

    /** 切片内容 */
    private String content;

    /** 元数据 */
    private Map<String, Object> metadata;
}
