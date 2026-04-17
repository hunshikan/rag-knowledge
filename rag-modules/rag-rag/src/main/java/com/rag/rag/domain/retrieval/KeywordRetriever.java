package com.rag.rag.domain.retrieval;

import com.rag.rag.infrastructure.dataobject.KnowledgeChunkWithScore;
import com.rag.rag.infrastructure.mapper.KnowledgeChunkMapper;
import com.rag.rag.infrastructure.config.RagProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 基于 MySQL FULLTEXT 的 BM25 关键词检索器
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeywordRetriever {

    private final KnowledgeChunkMapper knowledgeChunkMapper;
    private final RagProperties ragProperties;

    /**
     * 关键词检索
     * @param query 用户查询
     * @param topK 返回数量
     * @return 按 BM25 相关性降序排列的文档列表
     */
    public List<Document> search(String query, int topK) {
        if (query == null || query.trim().isEmpty()) {
            return Collections.emptyList();
        }

        try {
            List<KnowledgeChunkWithScore> results = knowledgeChunkMapper.fulltextSearch(query, topK);

            List<Document> documents = results.stream()
                    .map(chunk -> {
                        Map<String, Object> metadata = new HashMap<>();
                        metadata.put("bm25_score", chunk.getRelevanceScore());
                        metadata.put("title", chunk.getTitle() != null ? chunk.getTitle() : "");
                        metadata.put("source", chunk.getSource() != null ? chunk.getSource() : "");
                        // 将 metadata JSON 字符串解析到 map（简化处理）
                        if (chunk.getMetadata() != null && !chunk.getMetadata().isEmpty()) {
                            metadata.put("original_metadata", chunk.getMetadata());
                        }
                        return new Document(chunk.getChunkId(), chunk.getContent(), metadata);
                    })
                    .collect(Collectors.toList());

            log.info("关键词检索完成: query='{}', 命中{}条", query, documents.size());
            return documents;
        } catch (Exception e) {
            log.warn("关键词检索失败，返回空结果: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 使用默认 TopK 进行检索
     */
    public List<Document> search(String query) {
        return search(query, ragProperties.getRetrieval().getKeywordTopK());
    }
}
