package com.rag.rag.client.api;

import org.springframework.ai.document.Document;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * RAG 核心服务接口
 * 定义检索增强生成的公共能力契约
 * @author liupengtao
 * @date 2026-04-14
 */
public interface RagServiceApi {

    /**
     * 混合检索：向量 + 关键词双路召回 + RRF 融合
     *
     * @param query 查询文本
     * @return 融合后的文档列表
     */
    List<Document> hybridRetrieve(String query);

    /**
     * 检索相关文档（使用默认 topK）
     *
     * @param query 查询文本
     * @return 相似文档列表
     */
    List<Document> retrieve(String query);

    /**
     * 带上下文的流式聊天
     *
     * @param sessionId 会话ID
     * @param question  用户问题
     * @param documents 检索到的上下文文档
     * @return 流式响应
     */
    Flux<String> chatWithContext(String sessionId, String question, List<Document> documents);
}
