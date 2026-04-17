package com.rag.rag.client.api;

import org.springframework.ai.document.Document;

import java.util.List;

/**
 * 文档处理器接口
 * 定义文档切片处理的公共能力契约
 * @author liupengtao
 * @date 2026-04-14
 */
public interface DocumentProcessorApi {

    /**
     * 将文本内容切片并添加元数据
     *
     * @param text       文本内容
     * @param documentId 文档ID
     * @param title      文档标题
     * @param format     文档格式
     * @return 切片后的文档列表
     */
    List<Document> processText(String text, String documentId, String title, String format);
}
