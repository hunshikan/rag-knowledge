package com.rag.document.domain.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文档导入完成领域事件
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentImportedEvent {

    /** 文档ID */
    private String documentId;

    /** 文档标题 */
    private String title;

    /** 切片数量 */
    private Integer chunkCount;

    /** 文档状态 */
    private String status;

    /** 事件发生时间 */
    private LocalDateTime occurredAt;
}
