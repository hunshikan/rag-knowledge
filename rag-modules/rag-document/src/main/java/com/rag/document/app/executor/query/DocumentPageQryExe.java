package com.rag.document.app.executor.query;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rag.document.client.dto.clientobject.DocumentPageCO;
import com.rag.document.client.dto.query.DocumentPageQry;
import com.rag.document.domain.gateway.DocumentGateway;
import com.rag.document.domain.model.DocumentAggregate;
import com.rag.dto.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 文档分页查询执行器
 *
 * @author liupengtao
 * @date 2026/4/16
 */
@Component
@RequiredArgsConstructor
public class DocumentPageQryExe {

    private final DocumentGateway documentGateway;

    public PageResult<DocumentPageCO> execute(DocumentPageQry qry) {
        Page<DocumentAggregate> page = documentGateway.findPage(
                qry.getPageNum(), qry.getPageSize(), qry.getTitle(), qry.getFormat());

        return PageResult.<DocumentPageCO>builder()
                .list(page.getRecords().stream().map(this::toClientObject).toList())
                .totalCount(page.getTotal())
                .totalPage(page.getPages())
                .currentPage(page.getCurrent())
                .build();
    }

    private DocumentPageCO toClientObject(DocumentAggregate aggregate) {
        return DocumentPageCO.builder()
                .documentId(aggregate.getDocumentId())
                .title(aggregate.getTitle())
                .format(aggregate.getFormat())
                .chunkCount(aggregate.getChunkCount())
                .contentLength(aggregate.getContentLength())
                .status(aggregate.getStatus())
                .createTime(aggregate.getCreatedTime())
                .build();
    }
}
