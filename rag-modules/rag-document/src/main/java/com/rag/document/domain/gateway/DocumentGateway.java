package com.rag.document.domain.gateway;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rag.document.domain.model.DocumentAggregate;

/**
 * 文档网关接口
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public interface DocumentGateway {

    /**
     * 保存文档聚合根
     *
     * @param aggregate 文档聚合根
     */
    void save(DocumentAggregate aggregate);

    /**
     * 根据 documentId 查询文档
     *
     * @param documentId 文档ID
     * @return 文档聚合根，不存在返回 null
     */
    DocumentAggregate findByDocumentId(String documentId);

    /**
     * 根据 documentId 删除文档记录
     *
     * @param documentId 文档ID
     */
    void deleteByDocumentId(String documentId);

    /**
     * 更新文档聚合根
     *
     * @param aggregate 文档聚合根
     */
    void update(DocumentAggregate aggregate);

    /**
     * 分页查询文档列表
     *
     * @param pageNum  当前页码
     * @param pageSize 每页条数
     * @param title    标题模糊搜索（可为 null）
     * @param format   格式筛选（可为 null）
     * @return 分页结果
     */
    Page<DocumentAggregate> findPage(int pageNum, int pageSize, String title, String format);
}
