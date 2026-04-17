package com.rag.rag.domain.retrieval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.rag.infrastructure.config.RagProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Cross-Encoder 重排序组件
 * 调用 DashScope text-rerank API 对候选文档做语义相关性评分，按评分降序重排后返回 top-K 结果。
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
public class CrossEncoderReranker {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final RagProperties ragProperties;

    @Value("${spring.ai.dashscope.api-key}")
    private String apiKey;

    public CrossEncoderReranker(ObjectMapper objectMapper, RagProperties ragProperties) {
        this.restClient = RestClient.builder().build();
        this.objectMapper = objectMapper;
        this.ragProperties = ragProperties;
    }

    /**
     * 对候选文档做 DashScope text-rerank 语义相关性重排序
     *
     * @param query     用户查询
     * @param documents 候选文档列表
     * @return 重排序后的 top-K 文档列表
     */
    public List<Document> rerank(String query, List<Document> documents) {
        if (!ragProperties.getRerank().isEnabled()) {
            log.debug("Rerank 未启用，直接返回原始列表");
            return documents;
        }

        if (documents == null || documents.isEmpty()) {
            return documents;
        }

        if (documents.size() <= ragProperties.getRerank().getTopK()) {
            log.debug("候选文档数({})不超过 top-k({})，跳过重排", documents.size(), ragProperties.getRerank().getTopK());
            return documents;
        }

        log.info("开始 DashScope text-rerank 重排序: 查询='{}', 候选文档数={}, top-k={}, model={}",
                truncate(query, 50), documents.size(), ragProperties.getRerank().getTopK(), ragProperties.getRerank().getModel());

        try {
            long startTime = System.currentTimeMillis();
            String responseBody = callRerankApi(query, documents);
            long elapsed = System.currentTimeMillis() - startTime;

            List<Document> reranked = parseAndApplyScores(responseBody, documents);
            log.info("DashScope text-rerank 完成: 耗时={}ms, {}条 → top-{}条", elapsed, documents.size(), reranked.size());
            return reranked;
        } catch (Exception e) {
            log.warn("DashScope text-rerank 调用失败，降级返回原始列表: {}", e.getMessage(), e);
            return documents;
        }
    }

    /**
     * 调用 DashScope text-rerank HTTP API
     */
    private String callRerankApi(String query, List<Document> documents) {
        // 构造 documents 数组，截断到 docMaxChars
        List<String> docContents = documents.stream()
                .map(doc -> truncate(doc.getText(), ragProperties.getRerank().getDocMaxChars()))
                .collect(Collectors.toList());

        // 构造请求体
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("query", query);
        input.put("documents", docContents);

        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("top_n", ragProperties.getRerank().getTopK());
        parameters.put("return_documents", false);

        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("model", ragProperties.getRerank().getModel());
        requestBody.put("input", input);
        requestBody.put("parameters", parameters);

        // 使用 RestClient 发送请求
        String responseBody = restClient.post()
                .uri(ragProperties.getRerank().getApiUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + apiKey)
                .body(requestBody)
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(),
                        (request, response) -> {
                            throw new RuntimeException("DashScope text-rerank API 返回非 2xx 状态码: " + response.getStatusCode());
                        })
                .body(String.class);

        return responseBody;
    }

    /**
     * 解析 API 响应，将 relevance_score 写入 document metadata 并按评分降序返回 top-K
     */
    private List<Document> parseAndApplyScores(String responseBody, List<Document> documents) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode results = root.path("output").path("results");

            if (!results.isArray() || results.isEmpty()) {
                throw new RuntimeException("DashScope text-rerank 响应中无有效 results");
            }

            // 记录评分分布日志
            List<Map.Entry<Document, Double>> scored = new ArrayList<>();
            StringBuilder scoreLog = new StringBuilder("评分分布: ");

            for (JsonNode item : results) {
                int index = item.get("index").asInt();
                double relevanceScore = item.get("relevance_score").asDouble();

                if (index < 0 || index >= documents.size()) {
                    log.warn("DashScope 返回的 index={} 超出文档范围 [0, {})", index, documents.size());
                    continue;
                }

                Document doc = documents.get(index);
                Map<String, Object> metadata = new HashMap<>(doc.getMetadata());
                metadata.put("rerank_score", relevanceScore);
                String docId = doc.getId() != null ? doc.getId() : UUID.randomUUID().toString();
                Document enriched = new Document(docId, doc.getText(), metadata);
                scored.add(Map.entry(enriched, relevanceScore));

                scoreLog.append(String.format("[%d]=%.4f ", index, relevanceScore));
            }

            log.info("{}", scoreLog.toString().trim());

            // 按 relevance_score 降序排列
            scored.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

            return scored.stream()
                    .limit(ragProperties.getRerank().getTopK())
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toList());

        } catch (Exception e) {
            throw new RuntimeException("解析 DashScope text-rerank 响应失败: " + e.getMessage(), e);
        }
    }

    /**
     * 截断字符串
     */
    private String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }
}
