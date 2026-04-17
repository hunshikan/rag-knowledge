package com.rag.document.client.api;

import com.rag.document.client.dto.clientobject.DocumentDetailCO;
import com.rag.document.client.dto.clientobject.DocumentImportCO;
import com.rag.document.client.dto.clientobject.DocumentPageCO;
import com.rag.document.client.dto.clientobject.DocumentUpdateCO;
import com.rag.document.client.dto.command.DocumentDeleteCmd;
import com.rag.document.client.dto.command.DocumentImportCmd;
import com.rag.document.client.dto.command.DocumentUpdateCmd;
import com.rag.document.client.dto.query.DocumentPageQry;
import com.rag.dto.PageResult;

/**
 * 文档服务接口
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public interface DocumentServiceI {

    /**
     * 导入文档
     *
     * @param cmd 文档导入命令
     * @return 导入结果
     */
    DocumentImportCO importDocument(DocumentImportCmd cmd);

    /**
     * 删除文档
     *
     * @param cmd 文档删除命令
     */
    void deleteDocument(DocumentDeleteCmd cmd);

    /**
     * 更新文档
     *
     * @param cmd 文档更新命令
     * @return 更新结果
     */
    DocumentUpdateCO updateDocument(DocumentUpdateCmd cmd);

    /**
     * 分页查询文档列表
     *
     * @param qry 分页查询参数
     * @return 分页结果
     */
    PageResult<DocumentPageCO> pageDocument(DocumentPageQry qry);

    /**
     * 查询文档详情（含内容）
     *
     * @param documentId 文档ID
     * @return 文档详情
     */
    DocumentDetailCO getDocument(String documentId);
}
