package com.rag.ai.vectorstore;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Redis 向量数据库适配器
 * 基于 Spring AI 的 VectorStore 接口实现
 * 
 * 注意：DashScope Embedding API 限制每次最多处理 25 个文本，
 * 因此需要分批处理文档列表。
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisVectorStoreAdapter implements VectorStoreAdapter {

    private final VectorStore vectorStore;

    /**
     * 单批次处理文档数量
     * 
     * 由于以下限制，需要较小的批次大小：
     * 1. DashScope Embedding API 单次请求最大文本数限制
     * 2. Redis Pipeline 写入时单批数据量过大易触发远程服务器连接重置
     * 
     * 参考文档: https://help.aliyun.com/zh/model-studio/developer-reference/text-embedding-api
     */
    private static final int EMBEDDING_BATCH_SIZE = 3;

    /**
     * 最大重试次数
     */
    private static final int MAX_RETRY_ATTEMPTS = 3;

    /**
     * 重试间隔基础时间（毫秒）
     */
    private static final long RETRY_BASE_DELAY_MS = 1000;

    @Override
    public void addDocuments(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            log.warn("文档列表为空，跳过添加操作");
            return;
        }
        
        int totalSize = documents.size();
        log.info("向 Redis 向量数据库添加 {} 个文档", totalSize);
        
        // 分批处理，每批最多 EMBEDDING_BATCH_SIZE 个文档
        int batchCount = (int) Math.ceil((double) totalSize / EMBEDDING_BATCH_SIZE);
        
        for (int i = 0; i < batchCount; i++) {
            int fromIndex = i * EMBEDDING_BATCH_SIZE;
            int toIndex = Math.min(fromIndex + EMBEDDING_BATCH_SIZE, totalSize);
            List<Document> batch = documents.subList(fromIndex, toIndex);
            
            log.info("处理第 {}/{} 批, 文档数量: {}", i + 1, batchCount, batch.size());
            addWithRetry(new ArrayList<>(batch), i + 1, batchCount);
        }
        
        log.info("所有文档添加完成, 总数: {}", totalSize);
    }

    /**
     * 带重试机制的向量添加方法
     *
     * @param batch      待添加的文档批次
     * @param batchIndex 当前批次索引（用于日志）
     * @param totalBatch 总批次数（用于日志）
     */
    private void addWithRetry(List<Document> batch, int batchIndex, int totalBatch) {
        Exception lastException = null;
        
        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
            try {
                vectorStore.add(batch);
                log.info("第 {}/{} 批文档添加成功", batchIndex, totalBatch);
                return;
            } catch (Exception e) {
                lastException = e;
                log.warn("第 {}/{} 批文档添加失败, 第 {} 次尝试, 错误: {}", 
                        batchIndex, totalBatch, attempt, e.getMessage());
                
                if (attempt < MAX_RETRY_ATTEMPTS) {
                    long delay = RETRY_BASE_DELAY_MS * attempt;
                    log.info("等待 {} ms 后重试...", delay);
                    try {
                        TimeUnit.MILLISECONDS.sleep(delay);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("重试过程被中断", ie);
                    }
                }
            }
        }
        
        log.error("向量数据库添加文档失败, 批次: {}/{}, 已重试 {} 次", 
                batchIndex, totalBatch, MAX_RETRY_ATTEMPTS, lastException);
        throw new RuntimeException("向量数据库操作异常: " + lastException.getMessage(), lastException);
    }

    @Override
    public List<Document> similaritySearch(String query, int topK, double similarityThreshold) {
        if (query == null || query.isBlank()) {
            log.warn("搜索查询为空");
            return List.of();
        }
        try {
            log.info("执行相似度搜索, query='{}', topK={}, threshold={}", query, topK, similarityThreshold);
            SearchRequest request = SearchRequest.builder()
                    .query(query)
                    .topK(topK)
                    .similarityThreshold(similarityThreshold)
                    .build();
            List<Document> results = vectorStore.similaritySearch(request);
            log.info("搜索完成, 返回 {} 条结果", results.size());
            return results;
        } catch (Exception e) {
            String errorMessage = e.getMessage();
            // 当索引不存在时，返回空列表而不是抛异常
            if (errorMessage != null && errorMessage.contains("No such index")) {
                log.warn("向量索引不存在，返回空结果: {}", errorMessage);
                return List.of();
            }
            log.error("向量数据库搜索失败: {}", errorMessage, e);
            throw new RuntimeException("向量数据库搜索异常: " + errorMessage, e);
        }
    }

    /**
     * 单批次删除文档数量
     * 
     * 由于 Redis Pipeline 写入时单批数据量过大易触发远程服务器连接重置/超时，
     * 需要控制单次删除的批次大小
     */
    private static final int DELETE_BATCH_SIZE = 3;

    @Override
    public void deleteDocuments(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            log.warn("待删除的向量ID列表为空，跳过删除操作");
            return;
        }
        
        int totalSize = ids.size();
        log.info("从 Redis 向量数据库批量删除 {} 条向量", totalSize);
        
        // 分批处理，每批最多 DELETE_BATCH_SIZE 个ID
        int batchCount = (int) Math.ceil((double) totalSize / DELETE_BATCH_SIZE);
        
        for (int i = 0; i < batchCount; i++) {
            int fromIndex = i * DELETE_BATCH_SIZE;
            int toIndex = Math.min(fromIndex + DELETE_BATCH_SIZE, totalSize);
            List<String> batch = ids.subList(fromIndex, toIndex);
            
            log.info("处理第 {}/{} 批删除, ID数量: {}", i + 1, batchCount, batch.size());
            deleteWithRetry(new ArrayList<>(batch), i + 1, batchCount);
        }
        
        log.info("向量批量删除完成, 总数={}", totalSize);
    }

    /**
     * 带重试机制的向量删除方法
     *
     * @param batch      待删除的ID批次
     * @param batchIndex 当前批次索引（用于日志）
     * @param totalBatch 总批次数（用于日志）
     */
    private void deleteWithRetry(List<String> batch, int batchIndex, int totalBatch) {
        Exception lastException = null;
        
        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
            try {
                vectorStore.delete(batch);
                log.info("第 {}/{} 批向量删除成功", batchIndex, totalBatch);
                return;
            } catch (Exception e) {
                lastException = e;
                log.warn("第 {}/{} 批向量删除失败, 第 {} 次尝试, 错误: {}", 
                        batchIndex, totalBatch, attempt, e.getMessage());
                
                if (attempt < MAX_RETRY_ATTEMPTS) {
                    long delay = RETRY_BASE_DELAY_MS * attempt;
                    log.info("等待 {} ms 后重试...", delay);
                    try {
                        TimeUnit.MILLISECONDS.sleep(delay);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("重试过程被中断", ie);
                    }
                }
            }
        }
        
        log.error("向量数据库删除失败, 批次: {}/{}, 已重试 {} 次", 
                batchIndex, totalBatch, MAX_RETRY_ATTEMPTS, lastException);
        throw new RuntimeException("向量数据库删除异常: " + lastException.getMessage(), lastException);
    }

    @Override
    public String getType() {
        return "redis";
    }
}
