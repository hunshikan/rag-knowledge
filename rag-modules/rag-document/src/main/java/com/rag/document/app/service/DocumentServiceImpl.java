package com.rag.document.app.service;

import com.rag.document.app.executor.DocumentDeleteCmdExe;
import com.rag.document.app.executor.DocumentImportCmdExe;
import com.rag.document.app.executor.DocumentUpdateCmdExe;
import com.rag.document.app.executor.query.DocumentPageQryExe;
import com.rag.document.client.api.DocumentServiceI;
import com.rag.document.client.dto.clientobject.DocumentDetailCO;
import com.rag.document.client.dto.clientobject.DocumentImportCO;
import com.rag.document.client.dto.clientobject.DocumentPageCO;
import com.rag.document.client.dto.clientobject.DocumentUpdateCO;
import com.rag.document.client.dto.command.DocumentDeleteCmd;
import com.rag.document.client.dto.command.DocumentImportCmd;
import com.rag.document.client.dto.command.DocumentUpdateCmd;
import com.rag.document.client.dto.query.DocumentPageQry;
import com.rag.document.domain.gateway.DocumentGateway;
import com.rag.document.domain.model.DocumentAggregate;
import com.rag.dto.PageResult;
import com.rag.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 文档服务实现
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Service
@RequiredArgsConstructor
public class DocumentServiceImpl implements DocumentServiceI {

    private final DocumentImportCmdExe documentImportCmdExe;
    private final DocumentDeleteCmdExe documentDeleteCmdExe;
    private final DocumentUpdateCmdExe documentUpdateCmdExe;
    private final DocumentPageQryExe documentPageQryExe;
    private final DocumentGateway documentGateway;

    @Override
    public DocumentImportCO importDocument(DocumentImportCmd cmd) {
        return documentImportCmdExe.execute(cmd);
    }

    @Override
    public void deleteDocument(DocumentDeleteCmd cmd) {
        documentDeleteCmdExe.execute(cmd);
    }

    @Override
    public DocumentUpdateCO updateDocument(DocumentUpdateCmd cmd) {
        return documentUpdateCmdExe.execute(cmd);
    }

    @Override
    public PageResult<DocumentPageCO> pageDocument(DocumentPageQry qry) {
        return documentPageQryExe.execute(qry);
    }

    @Override
    public DocumentDetailCO getDocument(String documentId) {
        DocumentAggregate aggregate = documentGateway.findByDocumentId(documentId);
        if (aggregate == null) {
            throw new BusinessException("404", "文档不存在: " + documentId);
        }
        return DocumentDetailCO.builder()
                .documentId(aggregate.getDocumentId())
                .title(aggregate.getTitle())
                .format(aggregate.getFormat())
                .chunkCount(aggregate.getChunkCount())
                .contentLength(aggregate.getContentLength())
                .status(aggregate.getStatus())
                .content(aggregate.getContent())
                .createTime(aggregate.getCreatedTime())
                .build();
    }
}
