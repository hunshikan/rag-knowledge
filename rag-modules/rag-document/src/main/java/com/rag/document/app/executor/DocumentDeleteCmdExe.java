package com.rag.document.app.executor;

import com.rag.ai.vectorstore.VectorStoreAdapterFactory;
import com.rag.document.client.dto.command.DocumentDeleteCmd;
import com.rag.document.domain.gateway.DocumentGateway;
import com.rag.document.domain.model.DocumentAggregate;
import com.rag.exception.BusinessException;
import com.rag.rag.infrastructure.dataobject.KnowledgeChunkDO;
import com.rag.rag.infrastructure.mapper.KnowledgeChunkMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 文档删除命令执行器
 * 级联清理：Redis 向量 → knowledge_chunk → rag_document
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentDeleteCmdExe {

    private final DocumentGateway documentGateway;
    private final KnowledgeChunkMapper knowledgeChunkMapper;
    private final VectorStoreAdapterFactory vectorStoreAdapterFactory;

    @Transactional(rollbackFor = Exception.class)
    public void execute(DocumentDeleteCmd cmd) {
        String documentId = cmd.getDocumentId();

        // 1. 验证文档存在
        DocumentAggregate aggregate = documentGateway.findByDocumentId(documentId);
        if (aggregate == null) {
            throw new BusinessException("404", "文档不存在: " + documentId);
        }

        // 2. 查询该文档的所有切片 chunk_id
        List<KnowledgeChunkDO> chunks = knowledgeChunkMapper.findByDocumentId(documentId);
        List<String> chunkIds = chunks.stream()
                .map(KnowledgeChunkDO::getChunkId)
                .toList();

        // 3. 从 Redis 向量库删除（按 chunk_id 精确删除）
        if (!chunkIds.isEmpty()) {
            try {
                vectorStoreAdapterFactory.getAdapter().deleteDocuments(chunkIds);
                log.info("已从向量库删除 {} 条向量, documentId={}", chunkIds.size(), documentId);
            } catch (Exception e) {
                log.warn("向量库删除失败，继续执行 MySQL 清理: {}", e.getMessage());
            }
        }

        // 4. 从 MySQL knowledge_chunk 表删除
        int deletedChunks = knowledgeChunkMapper.deleteByDocumentId(documentId);
        log.info("已从 knowledge_chunk 删除 {} 条记录, documentId={}", deletedChunks, documentId);

        // 5. 从 rag_document 表删除
        documentGateway.deleteByDocumentId(documentId);
        log.info("文档删除完成, documentId={}, title={}", documentId, aggregate.getTitle());
    }
}
