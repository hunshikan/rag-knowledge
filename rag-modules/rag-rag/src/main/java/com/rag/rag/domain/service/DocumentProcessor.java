package com.rag.rag.domain.service;

import com.rag.rag.infrastructure.dataobject.KnowledgeChunkDO;
import com.rag.rag.infrastructure.mapper.KnowledgeChunkMapper;
import com.rag.rag.client.api.DocumentProcessorApi;
import com.rag.utils.JacksonUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 文档处理器
 * 负责将文本内容切片并添加元数据
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentProcessor implements DocumentProcessorApi {

    private final TextSplitter textSplitter;
    private final KnowledgeChunkMapper knowledgeChunkMapper;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 将文本内容切片并添加元数据
     *
     * @param content    文本内容
     * @param documentId 文档ID
     * @param title      文档标题
     * @param format     文档格式
     * @return 切片后的文档列表
     */
    @Override
    public List<Document> processText(String content, String documentId, String title, String format) {
        log.info("开始处理文档, documentId={}, title={}, format={}, contentLength={}", documentId, title, format, content.length());

        // 创建原始文档
        Document rawDocument = new Document(content);

        // 使用 TextSplitter 切片
        List<Document> chunks = textSplitter.apply(List.of(rawDocument));
        log.info("文档切片完成，共 {} 个片段", chunks.size());

        // 为每个 chunk 添加元数据
        String createTime = LocalDateTime.now().format(DATE_FORMATTER);
        List<Document> enrichedChunks = new java.util.ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            Document chunk = chunks.get(i);
            Map<String, Object> metadata = new HashMap<>(chunk.getMetadata());
            metadata.put("documentId", documentId);
            metadata.put("title", title);
            metadata.put("format", format);
            metadata.put("chunkIndex", i);
            metadata.put("createTime", createTime);

            enrichedChunks.add(new Document(chunk.getId(), chunk.getText(), metadata));
        }

        log.info("文档元数据添加完成, documentId={}, 共 {} 个片段", documentId, enrichedChunks.size());

        // 同步写入 MySQL（供 BM25 关键词检索）
        saveChunksToMySQL(enrichedChunks);

        return enrichedChunks;
    }

    /**
     * 批量写入 MySQL knowledge_chunk 表（供 BM25 检索）
     * 写入失败不阻断主流程，仅记录警告日志
     */
    private void saveChunksToMySQL(List<Document> documents) {
        List<KnowledgeChunkDO> chunks = documents.stream()
                .map(doc -> KnowledgeChunkDO.builder()
                        .chunkId(doc.getId())
                        .content(doc.getText())
                        .title(doc.getMetadata().getOrDefault("title", "").toString())
                        .source(doc.getMetadata().getOrDefault("source", "").toString())
                        .metadata(JacksonUtil.toJson(doc.getMetadata()))
                        .build())
                .toList();

        int successCount = 0;
        for (KnowledgeChunkDO chunk : chunks) {
            try {
                knowledgeChunkMapper.insert(chunk);
                successCount++;
            } catch (Exception e) {
                log.warn("MySQL 写入失败（chunkId={}）: {}", chunk.getChunkId(), e.getMessage());
            }
        }
        log.info("MySQL 双写完成，成功 {}/{} 条", successCount, chunks.size());
    }
}
