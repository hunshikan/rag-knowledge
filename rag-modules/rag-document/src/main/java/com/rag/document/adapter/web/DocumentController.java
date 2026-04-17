package com.rag.document.adapter.web;

import com.rag.document.client.api.DocumentServiceI;
import com.rag.document.client.dto.clientobject.DocumentDetailCO;
import com.rag.document.client.dto.clientobject.DocumentImportCO;
import com.rag.document.client.dto.clientobject.DocumentPageCO;
import com.rag.document.client.dto.clientobject.DocumentUpdateCO;
import com.rag.document.client.dto.command.DocumentDeleteCmd;
import com.rag.document.client.dto.command.DocumentImportCmd;
import com.rag.document.client.dto.command.DocumentUpdateCmd;
import com.rag.document.client.dto.query.DocumentPageQry;
import com.rag.dto.PageResult;
import com.rag.dto.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 文档管理 REST 接口
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/document")
@RequiredArgsConstructor
@Tag(name = "文档管理", description = "知识库文档导入与管理接口")
public class DocumentController {

    private final DocumentServiceI documentService;

    /**
     * 导入文档
     */
    @Operation(summary = "导入文档", description = "接收 Markdown 或 TXT 格式的文本内容，自动切片并向量化存储到知识库")
    @PostMapping("/import")
    public Result<DocumentImportCO> importDocument(@RequestBody @Valid DocumentImportCmd cmd) {
        log.info("收到文档导入请求, title={}, format={}", cmd.getTitle(), cmd.getFormat());
        DocumentImportCO result = documentService.importDocument(cmd);
        return Result.ok(result);
    }

    /**
     * 删除文档
     */
    @Operation(summary = "删除文档", description = "删除指定文档，同时清理向量库和 MySQL 数据")
    @DeleteMapping("/{documentId}")
    public Result<Void> deleteDocument(@PathVariable String documentId) {
        log.info("收到文档删除请求, documentId={}", documentId);
        DocumentDeleteCmd cmd = new DocumentDeleteCmd();
        cmd.setDocumentId(documentId);
        documentService.deleteDocument(cmd);
        return Result.ok();
    }

    /**
     * 更新文档
     */
    @Operation(summary = "更新文档", description = "更新文档内容，自动重新切片并向量化")
    @PutMapping("/{documentId}")
    public Result<DocumentUpdateCO> updateDocument(
            @PathVariable String documentId,
            @RequestBody @Valid DocumentUpdateCmd cmd) {
        log.info("收到文档更新请求, documentId={}, title={}", documentId, cmd.getTitle());
        cmd.setDocumentId(documentId);
        DocumentUpdateCO result = documentService.updateDocument(cmd);
        return Result.ok(result);
    }

    /**
     * 分页查询文档列表
     */
    @Operation(summary = "分页查询文档", description = "分页查询文档列表，支持按标题模糊搜索和格式筛选")
    @GetMapping("/page")
    public Result<PageResult<DocumentPageCO>> pageDocument(DocumentPageQry qry) {
        log.info("收到文档分页查询请求, pageNum={}, pageSize={}", qry.getPageNum(), qry.getPageSize());
        PageResult<DocumentPageCO> result = documentService.pageDocument(qry);
        return Result.ok(result);
    }

    /**
     * 查询文档详情（含内容）
     */
    @Operation(summary = "查询文档详情", description = "根据文档ID查询文档详情，包含原始内容")
    @GetMapping("/detail/{documentId}")
    public Result<DocumentDetailCO> getDocument(@PathVariable String documentId) {
        log.info("收到文档详情查询请求, documentId={}", documentId);
        DocumentDetailCO result = documentService.getDocument(documentId);
        return Result.ok(result);
    }
}
