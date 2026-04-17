package com.rag.rag.domain.service;

import com.rag.ai.memory.ConversationSummaryManager;
import com.rag.rag.client.api.RagServiceApi;
import com.rag.rag.domain.query.QueryRewriter;
import com.rag.rag.domain.retrieval.ContextCompressor;
import com.rag.rag.domain.retrieval.CrossEncoderReranker;
import com.rag.rag.domain.retrieval.KeywordRetriever;
import com.rag.rag.domain.retrieval.RetrievalFusion;
import com.rag.ai.vectorstore.VectorStoreAdapter;
import com.rag.ai.vectorstore.VectorStoreAdapterFactory;
import com.rag.rag.infrastructure.config.RagProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.stream.Collectors;

/**
 * RAG 核心服务
 * 提供检索增强生成的核心能力
 * @author liupengtao
 * @date 2026-04-14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RagService implements RagServiceApi {

    private final VectorStoreAdapterFactory vectorStoreAdapterFactory;
    private final ChatClient chatClient;
    private final ChatMemory chatMemory;
    private final KeywordRetriever keywordRetriever;
    private final RetrievalFusion retrievalFusion;
    private final QueryRewriter queryRewriter;
    private final CrossEncoderReranker crossEncoderReranker;
    private final ContextCompressor contextCompressor;
    private final ConversationSummaryManager conversationSummaryManager;
    private final RagProperties ragProperties;

    private static final String SYSTEM_PROMPT_TEMPLATE = """
            你是一个智能文档助手。请严格根据以下提供的文档内容来回答用户的问题。
            如果文档中没有相关信息，请明确告知用户"根据已有文档，未找到相关信息"。
            不要编造任何不在文档中的内容。
            
            参考文档：
            {context}
            """;

    private static final double DEFAULT_SIMILARITY_THRESHOLD = 0.5;

    /**
     * 检索相关文档（使用默认 topK）
     *
     * @param query 查询文本
     * @return 相似文档列表
     */
    @Override
    public List<Document> retrieve(String query) {
        return retrieve(query, ragProperties.getRetrieval().getFinalTopK());
    }

    /**
     * 检索相关文档
     *
     * @param query 查询文本
     * @param topK  返回的最大文档数
     * @return 相似文档列表
     */
    public List<Document> retrieve(String query, int topK) {
        log.info("开始检索, query={}, topK={}", query, topK);
        VectorStoreAdapter adapter = vectorStoreAdapterFactory.getAdapter();
        List<Document> results = adapter.similaritySearch(query, topK, DEFAULT_SIMILARITY_THRESHOLD);
        log.info("检索完成，找到 {} 条结果", results.size());
        return results;
    }

    /**
     * 混合检索：向量 + 关键词双路召回 + RRF 融合
     *
     * @param query 查询文本
     * @return 融合后的文档列表
     */
    @Override
    public List<Document> hybridRetrieve(String query) {
        // Query 改写
        String rewrittenQuery = queryRewriter.rewrite(query);
        log.info("Query改写: [{}] → [{}]", query, rewrittenQuery);

        log.info("执行混合检索: query='{}', vectorTopK={}, keywordTopK={}", rewrittenQuery, ragProperties.getRetrieval().getVectorTopK(), ragProperties.getRetrieval().getKeywordTopK());

        // 向量检索
        VectorStoreAdapter adapter = vectorStoreAdapterFactory.getAdapter();
        List<Document> vectorResults = adapter.similaritySearch(rewrittenQuery, ragProperties.getRetrieval().getVectorTopK(), DEFAULT_SIMILARITY_THRESHOLD);
        log.info("向量检索命中: {}条", vectorResults.size());

        // 关键词检索
        List<Document> keywordResults = keywordRetriever.search(rewrittenQuery, ragProperties.getRetrieval().getKeywordTopK());
        log.info("关键词检索命中: {}条", keywordResults.size());

        // RRF 融合
        List<Document> fusedResults = retrievalFusion.fuse(vectorResults, keywordResults, ragProperties.getRetrieval().getFinalTopK());
        log.info("RRF融合后: {}条", fusedResults.size());

        // Cross-Encoder 重排序（需要用改写后的查询）
        List<Document> rerankedResults = crossEncoderReranker.rerank(rewrittenQuery, fusedResults);
        log.info("重排序完成: {} → {} 条", fusedResults.size(), rerankedResults.size());

        // 上下文压缩
        List<Document> compressedResults = contextCompressor.compress(rerankedResults);
        log.info("上下文压缩完成: {} → {} 条", rerankedResults.size(), compressedResults.size());

        return compressedResults;
    }

    /**
     * 带上下文的流式聊天
     *
     * @param sessionId   会话ID
     * @param userMessage 用户消息
     * @param contexts    检索到的上下文文档
     * @return 流式响应
     */
    @Override
    public Flux<String> chatWithContext(String sessionId, String userMessage, List<Document> contexts) {
        log.info("开始流式聊天, sessionId={}, userMessage={}", sessionId, userMessage);

        String contextPrompt = buildContextPrompt(contexts);
        String systemPrompt = SYSTEM_PROMPT_TEMPLATE.replace("{context}", contextPrompt);

        // 获取对话摘要，如果存在则追加到 system prompt
        String summary = conversationSummaryManager.getSummary(sessionId);
        if (summary != null && !summary.isEmpty()) {
            systemPrompt += "\n\n[历史对话摘要]\n" + summary;
            log.debug("已注入对话摘要到 system prompt [sessionId={}]", sessionId);
        }

        return chatClient.prompt()
                .system(systemPrompt)
                .user(userMessage)
                .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, sessionId))
                .stream()
                .content();
    }

    /**
     * 将检索到的文档组装为上下文字符串
     *
     * @param documents 文档列表
     * @return 上下文字符串
     */
    public String buildContextPrompt(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return "无相关文档内容";
        }
        return documents.stream()
                .map(doc -> {
                    String title = doc.getMetadata().getOrDefault("title", "未知文档").toString();
                    return "【" + title + "】\n" + doc.getText();
                })
                .collect(Collectors.joining("\n\n---\n\n"));
    }
}
