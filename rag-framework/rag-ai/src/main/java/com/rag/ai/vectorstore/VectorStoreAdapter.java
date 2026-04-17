package com.rag.ai.vectorstore;

import org.springframework.ai.document.Document;

import java.util.List;

/**
 * 向量数据库适配器接口
 * 定义统一的向量操作方法，支持多种向量数据库实现
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public interface VectorStoreAdapter {

    /**
     * 添加文档到向量数据库
     *
     * @param documents 文档列表
     */
    void addDocuments(List<Document> documents);

    /**
     * 相似度搜索
     *
     * @param query               查询文本
     * @param topK                返回的最大文档数
     * @param similarityThreshold 相似度阈值
     * @return 相似文档列表
     */
    List<Document> similaritySearch(String query, int topK, double similarityThreshold);

    /**
     * 批量删除向量文档
     *
     * @param ids 向量文档ID列表（chunk_id）
     */
    void deleteDocuments(List<String> ids);

    /**
     * 获取适配器类型名称
     *
     * @return 适配器类型
     */
    String getType();
}
