package com.rag.rag.domain.retrieval;

import com.rag.rag.infrastructure.config.RagProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 上下文压缩器
 * 对 RRF 融合后的文档列表进行压缩处理，去除冗余内容，控制总量
 *
 * 压缩策略：
 *   1. 内容去重：内容前 N 个字符相同的文档视为重复，仅保留靠前的那条
 *   2. 单文档截断：超过 chunkMaxChars 的文档内容截断
 *   3. 总量控制：累计 token 估算（中文按字符数/2），超过 maxTokens 时停止添加
 *   4. 按相关性排序：保持输入顺序（假设已经是相关性排序好的）
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContextCompressor {

    private final RagProperties ragProperties;

    /**
     * 压缩文档列表
     *
     * @param documents 原始文档列表（已按相关性排序）
     * @return 压缩去重后的文档列表
     */
    public List<Document> compress(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return new ArrayList<>();
        }

        if (!ragProperties.getContextCompression().isEnabled()) {
            log.debug("[ContextCompressor] 上下文压缩已禁用，返回原始列表，文档数={}", documents.size());
            return documents;
        }

        // Step 1: 基于内容前缀去重
        List<Document> deduplicated = deduplicate(documents);

        // Step 2: 单文档内容截断
        List<Document> truncated = truncateDocuments(deduplicated);

        // Step 3: 按累计 token 总量控制
        List<Document> result = limitByTokens(truncated);

        log.info("[ContextCompressor] 压缩完成: 原始={}条 → 去重={}条 → 截断={}条 → 最终={}条",
                documents.size(), deduplicated.size(), truncated.size(), result.size());

        return result;
    }

    // ==================== 私有方法 ====================

    /**
     * 基于内容前缀去重，前 dedupPrefixLength 个字符相同则视为重复
     */
    private List<Document> deduplicate(List<Document> documents) {
        List<Document> result = new ArrayList<>();
        Set<String> seenPrefixes = new LinkedHashSet<>();

        for (Document doc : documents) {
            String content = doc.getText();
            if (content == null || content.isBlank()) {
                continue;
            }

            String prefix = content.substring(0, Math.min(ragProperties.getContextCompression().getDedupPrefixLength(), content.length())).trim();
            if (!seenPrefixes.contains(prefix)) {
                seenPrefixes.add(prefix);
                result.add(doc);
            } else {
                log.debug("[ContextCompressor] 去重文档: prefix='{}'", prefix);
            }
        }
        return result;
    }

    /**
     * 截断超长文档内容
     */
    private List<Document> truncateDocuments(List<Document> documents) {
        List<Document> result = new ArrayList<>();
        for (Document doc : documents) {
            String content = doc.getText();
            if (content != null && content.length() > ragProperties.getContextCompression().getChunkMaxChars()) {
                String truncatedContent = content.substring(0, ragProperties.getContextCompression().getChunkMaxChars()) + "…";
                // 创建新 Document，保留原始 metadata
                Document truncatedDoc = new Document(doc.getId(), truncatedContent, doc.getMetadata());
                result.add(truncatedDoc);
            } else {
                result.add(doc);
            }
        }
        return result;
    }

    /**
     * 按累计 token 数控制总量（中文按字符数估算，1个中文字符 ≈ 1个token）
     */
    private List<Document> limitByTokens(List<Document> documents) {
        List<Document> result = new ArrayList<>();
        int accumulatedTokens = 0;

        for (Document doc : documents) {
            String content = doc.getText();
            int charLen = (content != null) ? content.length() : 0;
            // 中文按字符数估算 token（1个中文字符 ≈ 1个token）
            int estimatedTokens = charLen;

            if (accumulatedTokens + estimatedTokens > ragProperties.getContextCompression().getMaxTokens()) {
                log.debug("[ContextCompressor] token 总量已达上限({}/{}), 停止添加", accumulatedTokens, ragProperties.getContextCompression().getMaxTokens());
                break;
            }
            result.add(doc);
            accumulatedTokens += estimatedTokens;
        }

        log.info("[ContextCompressor] token 估算: 累计约{}个token, 上限{}个token", accumulatedTokens, ragProperties.getContextCompression().getMaxTokens());
        return result;
    }
}
