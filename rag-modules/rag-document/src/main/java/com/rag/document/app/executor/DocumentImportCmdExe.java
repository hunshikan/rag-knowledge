package com.rag.document.app.executor;

import cn.hutool.core.util.IdUtil;
import com.rag.document.client.dto.clientobject.DocumentImportCO;
import com.rag.document.client.dto.command.DocumentImportCmd;
import com.rag.document.domain.event.DocumentImportedEvent;
import com.rag.document.domain.gateway.DocumentGateway;
import com.rag.document.domain.model.DocumentAggregate;
import com.rag.document.domain.service.DocumentDomainService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 文档导入命令执行器
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentImportCmdExe {

    private final DocumentDomainService documentDomainService;
    private final DocumentGateway documentGateway;

    /**
     * 执行文档导入命令
     *
     * @param cmd 文档导入命令
     * @return 导入结果
     */
    public DocumentImportCO execute(DocumentImportCmd cmd) {
        // 1. 生成唯一 documentId
        String documentId = IdUtil.simpleUUID();
        String title = cmd.getTitle() != null ? cmd.getTitle() : "untitled";
        String format = cmd.getFormat() != null ? cmd.getFormat() : "txt";

        log.info("开始处理文档导入命令, documentId={}, title={}, format={}", documentId, title, format);

        String status;
        int chunkCount;

        try {
            // 2. 调用领域服务进行切片和向量化
            chunkCount = documentDomainService.processAndStore(cmd.getContent(), documentId, title, format);
            status = "success";
        } catch (Exception e) {
            log.error("文档导入失败, documentId={}", documentId, e);
            chunkCount = 0;
            status = "failed";
        }

        // 3. 构建聚合根并保存到 MySQL
        DocumentAggregate aggregate = DocumentAggregate.builder()
                .documentId(documentId)
                .title(title)
                .format(format)
                .chunkCount(chunkCount)
                .contentLength(cmd.getContent().length())
                .status(status)
                .content(cmd.getContent())
                .createdTime(LocalDateTime.now())
                .build();

        documentGateway.save(aggregate);

        // 4. 发布领域事件
        DocumentImportedEvent event = DocumentImportedEvent.builder()
                .documentId(documentId)
                .title(title)
                .chunkCount(chunkCount)
                .status(status)
                .occurredAt(LocalDateTime.now())
                .build();
        log.info("领域事件已发布: {}", event);

        // 5. 返回响应
        return DocumentImportCO.builder()
                .documentId(documentId)
                .chunks(chunkCount)
                .status(status)
                .build();
    }
}
