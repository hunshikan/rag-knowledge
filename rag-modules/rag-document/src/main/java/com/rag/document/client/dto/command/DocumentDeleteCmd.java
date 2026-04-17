package com.rag.document.client.dto.command;

import com.rag.dto.Command;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 文档删除命令对象
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DocumentDeleteCmd extends Command {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 待删除的文档ID */
    private String documentId;
}
