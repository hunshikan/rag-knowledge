package com.rag.rag.domain.retrieval;

import com.rag.rag.infrastructure.config.RagProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * RRF（Reciprocal Rank Fusion）检索结果融合
 * 公式：score(d) = Σ 1 / (k + rank + 1)
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RetrievalFusion {

    private final RagProperties ragProperties;

    /**
     * 融合多路检索结果
     * @param vectorResults 向量检索结果（已按相关性降序）
     * @param keywordResults 关键词检索结果（已按相关性降序）
     * @param topK 最终返回数量
     * @return 融合后的文档列表
     */
    public List<Document> fuse(List<Document> vectorResults,
                                List<Document> keywordResults,
                                int topK) {
        Map<String, Document> documentMap = new LinkedHashMap<>();
        Map<String, Double> rrfScores = new HashMap<>();

        // 计算向量路 RRF 分数
        for (int rank = 0; rank < vectorResults.size(); rank++) {
            Document doc = vectorResults.get(rank);
            String key = getDocumentKey(doc);
            double rrfScore = 1.0 / (ragProperties.getRetrieval().getRrfK() + rank + 1);
            documentMap.putIfAbsent(key, doc);
            rrfScores.merge(key, rrfScore, Double::sum);
        }

        // 计算关键词路 RRF 分数
        for (int rank = 0; rank < keywordResults.size(); rank++) {
            Document doc = keywordResults.get(rank);
            String key = getDocumentKey(doc);
            double rrfScore = 1.0 / (ragProperties.getRetrieval().getRrfK() + rank + 1);
            documentMap.putIfAbsent(key, doc);
            rrfScores.merge(key, rrfScore, Double::sum);
        }

        // 构建向量路和关键词路的 key 集合，用于判断来源
        Set<String> vectorKeys = vectorResults.stream()
                .map(this::getDocumentKey)
                .collect(Collectors.toSet());
        Set<String> keywordKeys = keywordResults.stream()
                .map(this::getDocumentKey)
                .collect(Collectors.toSet());

        // 按 RRF 分数降序排列，取 TopK
        List<Document> results = rrfScores.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(topK)
                .map(entry -> {
                    Document doc = documentMap.get(entry.getKey());
                    Map<String, Object> metadata = new HashMap<>(doc.getMetadata());
                    metadata.put("rrf_score", entry.getValue());
                    // 判断是否同时命中两路
                    boolean inVector = vectorKeys.contains(entry.getKey());
                    boolean inKeyword = keywordKeys.contains(entry.getKey());
                    if (inVector && inKeyword) {
                        metadata.put("retrieval_source", "HYBRID");
                    } else if (inVector) {
                        metadata.put("retrieval_source", "VECTOR");
                    } else {
                        metadata.put("retrieval_source", "KEYWORD");
                    }
                    return new Document(doc.getId(), doc.getText(), metadata);
                })
                .collect(Collectors.toList());

        log.info("RRF融合完成: 向量路{}条 + 关键词路{}条 → 融合后{}条",
                vectorResults.size(), keywordResults.size(), results.size());
        return results;
    }

    /**
     * 获取文档去重键
     * 优先使用 document id，其次使用 content 前 50 字符
     */
    private String getDocumentKey(Document doc) {
        if (doc.getId() != null && !doc.getId().isEmpty()) {
            return doc.getId();
        }
        String text = doc.getText();
        return text != null && text.length() > 50 ? text.substring(0, 50) : text;
    }
}
