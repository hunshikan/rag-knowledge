package com.rag.document.domain.service;

import com.rag.rag.client.api.DocumentProcessorApi;
import com.rag.ai.vectorstore.VectorStoreAdapterFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 文档领域服务
 * 负责核心的文档切片 + 向量化逻辑
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentDomainService {

    private final DocumentProcessorApi documentProcessor;
    private final VectorStoreAdapterFactory vectorStoreAdapterFactory;

    /**
     * 处理文档并存入向量数据库
     *
     * @param content    文档内容
     * @param documentId 文档ID
     * @param title      文档标题
     * @param format     文档格式
     * @return 切片数量
     */
    public int processAndStore(String content, String documentId, String title, String format) {
        log.info("领域服务开始处理文档, documentId={}, title={}", documentId, title);

        // 1. 调用 DocumentProcessor 将文本切片并添加元数据
        List<Document> chunks = documentProcessor.processText(content, documentId, title, format);
        log.info("文档切片完成, documentId={}, chunks={}", documentId, chunks.size());

        // 2. 调用向量数据库适配器批量写入
        vectorStoreAdapterFactory.getAdapter().addDocuments(chunks);
        log.info("文档向量化写入完成, documentId={}, chunks={}", documentId, chunks.size());

        return chunks.size();
    }
}
