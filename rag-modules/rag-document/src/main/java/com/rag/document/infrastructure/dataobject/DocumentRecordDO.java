package com.rag.document.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.rag.mybatis.entity.BaseDO;
import lombok.Data;

/**
 * 文档持久化实体（对应 rag_document 表）
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@TableName("rag_document")
public class DocumentRecordDO extends BaseDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String documentId;

    private String title;

    private String format;

    private Integer chunkCount;

    private Integer contentLength;

    private String status;

    /** 文档原始内容 */
    private String content;

}
