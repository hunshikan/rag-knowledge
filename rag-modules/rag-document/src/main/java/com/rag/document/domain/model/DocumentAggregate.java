package com.rag.document.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文档聚合根
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentAggregate {

    /** 文档唯一标识（UUID） */
    private String documentId;

    /** 文档标题 */
    private String title;

    /** 文档格式：markdown / txt */
    private String format;

    /** 切片数量 */
    private Integer chunkCount;

    /** 原始内容长度 */
    private Integer contentLength;

    /** 文档状态：success / failed */
    private String status;

    /** 文档原始内容 */
    private String content;

    /** 创建时间 */
    private LocalDateTime createdTime;
}
