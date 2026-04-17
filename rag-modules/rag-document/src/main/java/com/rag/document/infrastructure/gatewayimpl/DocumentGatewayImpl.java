package com.rag.document.infrastructure.gatewayimpl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rag.document.domain.gateway.DocumentGateway;
import com.rag.document.domain.model.DocumentAggregate;
import com.rag.document.infrastructure.convertor.DocumentConvertor;
import com.rag.document.infrastructure.dataobject.DocumentRecordDO;
import com.rag.document.infrastructure.mapper.DocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 文档网关实现
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class DocumentGatewayImpl implements DocumentGateway {

    private final DocumentMapper documentMapper;
    private final DocumentConvertor documentConvertor;

    @Override
    public void save(DocumentAggregate aggregate) {
        DocumentRecordDO record = documentConvertor.toDataObject(aggregate);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        documentMapper.insert(record);
        log.info("文档元信息已保存到数据库, documentId={}", aggregate.getDocumentId());
    }

    @Override
    public DocumentAggregate findByDocumentId(String documentId) {
        LambdaQueryWrapper<DocumentRecordDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DocumentRecordDO::getDocumentId, documentId);
        DocumentRecordDO record = documentMapper.selectOne(wrapper);
        if (record == null) {
            return null;
        }
        return documentConvertor.toDomain(record);
    }

    @Override
    public void deleteByDocumentId(String documentId) {
        LambdaQueryWrapper<DocumentRecordDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DocumentRecordDO::getDocumentId, documentId);
        documentMapper.delete(wrapper);
        log.info("文档记录已从数据库删除, documentId={}", documentId);
    }

    @Override
    public void update(DocumentAggregate aggregate) {
        DocumentRecordDO record = documentConvertor.toDataObject(aggregate);
        record.setUpdateTime(LocalDateTime.now());
        LambdaUpdateWrapper<DocumentRecordDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(DocumentRecordDO::getDocumentId, aggregate.getDocumentId());
        documentMapper.update(record, wrapper);
        log.info("文档记录已更新, documentId={}", aggregate.getDocumentId());
    }

    @Override
    public Page<DocumentAggregate> findPage(int pageNum, int pageSize, String title, String format) {
        LambdaQueryWrapper<DocumentRecordDO> wrapper = new LambdaQueryWrapper<>();
        if (title != null && !title.isBlank()) {
            wrapper.like(DocumentRecordDO::getTitle, title);
        }
        if (format != null && !format.isBlank()) {
            wrapper.eq(DocumentRecordDO::getFormat, format);
        }
        wrapper.orderByDesc(DocumentRecordDO::getCreateTime);

        Page<DocumentRecordDO> page = documentMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);

        Page<DocumentAggregate> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream()
                .map(documentConvertor::toDomain)
                .toList());
        return result;
    }
}
