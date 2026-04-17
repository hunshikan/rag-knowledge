package com.rag.document.app.executor;

import com.rag.ai.vectorstore.VectorStoreAdapterFactory;
import com.rag.document.client.dto.clientobject.DocumentUpdateCO;
import com.rag.document.client.dto.command.DocumentUpdateCmd;
import com.rag.document.domain.gateway.DocumentGateway;
import com.rag.document.domain.model.DocumentAggregate;
import com.rag.document.domain.service.DocumentDomainService;
import com.rag.exception.BusinessException;
import com.rag.rag.infrastructure.dataobject.KnowledgeChunkDO;
import com.rag.rag.infrastructure.mapper.KnowledgeChunkMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 文档更新命令执行器
 * 先删旧数据，再重新导入
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentUpdateCmdExe {

    private final DocumentDomainService documentDomainService;
    private final DocumentGateway documentGateway;
    private final KnowledgeChunkMapper knowledgeChunkMapper;
    private final VectorStoreAdapterFactory vectorStoreAdapterFactory;

    @Transactional(rollbackFor = Exception.class)
    public DocumentUpdateCO execute(DocumentUpdateCmd cmd) {
        String documentId = cmd.getDocumentId();

        // 1. 验证文档存在
        DocumentAggregate aggregate = documentGateway.findByDocumentId(documentId);
        if (aggregate == null) {
            throw new BusinessException("404", "文档不存在: " + documentId);
        }

        String newTitle = cmd.getTitle() != null ? cmd.getTitle() : aggregate.getTitle();
        String newFormat = cmd.getFormat() != null ? cmd.getFormat() : aggregate.getFormat();
        String newContent = aggregate.getContent();
        int newChunkCount = aggregate.getChunkCount();
        int newContentLength = aggregate.getContentLength();

        // 2. 如果内容有变更，重新切片和向量化
        if (cmd.getContent() != null && !cmd.getContent().isBlank()) {
            // 2.1 查询旧切片 chunk_ids
            List<KnowledgeChunkDO> oldChunks = knowledgeChunkMapper.findByDocumentId(documentId);
            List<String> oldChunkIds = oldChunks.stream()
                    .map(KnowledgeChunkDO::getChunkId)
                    .toList();

            // 2.2 删除 Redis 向量
            if (!oldChunkIds.isEmpty()) {
                try {
                    vectorStoreAdapterFactory.getAdapter().deleteDocuments(oldChunkIds);
                    log.info("已删除旧向量 {} 条, documentId={}", oldChunkIds.size(), documentId);
                } catch (Exception e) {
                    log.warn("旧向量删除失败: {}", e.getMessage());
                }
            }

            // 2.3 删除 MySQL 旧切片
            knowledgeChunkMapper.deleteByDocumentId(documentId);

            // 2.4 重新处理新内容（复用 processAndStore，保持同一 documentId）
            newChunkCount = documentDomainService.processAndStore(
                    cmd.getContent(), documentId, newTitle, newFormat);
            newContentLength = cmd.getContent().length();
            newContent = cmd.getContent();
            log.info("文档内容已更新, documentId={}, newChunkCount={}", documentId, newChunkCount);
        }

        // 3. 更新文档元数据
        DocumentAggregate updated = DocumentAggregate.builder()
                .documentId(documentId)
                .title(newTitle)
                .format(newFormat)
                .chunkCount(newChunkCount)
                .contentLength(newContentLength)
                .status("success")
                .content(newContent)
                .createdTime(aggregate.getCreatedTime())
                .build();
        documentGateway.update(updated);

        return DocumentUpdateCO.builder()
                .documentId(documentId)
                .title(newTitle)
                .chunkCount(newChunkCount)
                .status("success")
                .build();
    }
}
