package com.rag.document.infrastructure.convertor;

import com.rag.document.domain.model.DocumentAggregate;
import com.rag.document.infrastructure.dataobject.DocumentRecordDO;
import org.springframework.stereotype.Component;

/**
 * 文档对象转换器
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Component
public class DocumentConvertor {

    /**
     * 聚合根 → 持久化对象
     *
     * @param aggregate 文档聚合根
     * @return 持久化数据对象
     */
    public DocumentRecordDO toDataObject(DocumentAggregate aggregate) {
        DocumentRecordDO record = new DocumentRecordDO();
        record.setDocumentId(aggregate.getDocumentId());
        record.setTitle(aggregate.getTitle());
        record.setFormat(aggregate.getFormat());
        record.setChunkCount(aggregate.getChunkCount());
        record.setContentLength(aggregate.getContentLength());
        record.setStatus(aggregate.getStatus());
        record.setContent(aggregate.getContent());
        return record;
    }

    /**
     * 持久化对象 → 聚合根
     *
     * @param record 持久化数据对象
     * @return 文档聚合根
     */
    public DocumentAggregate toDomain(DocumentRecordDO record) {
        return DocumentAggregate.builder()
                .documentId(record.getDocumentId())
                .title(record.getTitle())
                .format(record.getFormat())
                .chunkCount(record.getChunkCount())
                .contentLength(record.getContentLength())
                .status(record.getStatus())
                .content(record.getContent())
                .createdTime(record.getCreateTime())
                .build();
    }
}
