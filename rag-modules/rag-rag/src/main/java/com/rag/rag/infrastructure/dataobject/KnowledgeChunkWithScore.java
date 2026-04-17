package com.rag.rag.infrastructure.dataobject;

import lombok.Data;

/**
 * 带相关性分数的知识库切片查询结果，用于 FULLTEXT 检索返回
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
public class KnowledgeChunkWithScore {
    private String chunkId;
    private String content;
    private String title;
    private String source;
    private String metadata;
    private Double relevanceScore;
}
