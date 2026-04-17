package com.rag.document;

import com.rag.document.client.dto.clientobject.DocumentImportCO;
import com.rag.document.client.dto.command.DocumentImportCmd;
import com.rag.document.app.executor.DocumentImportCmdExe;
import com.rag.document.domain.gateway.DocumentGateway;
import com.rag.document.domain.service.DocumentDomainService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 文档导入命令处理器单元测试
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentImportCmdExe 文档导入流程测试")
class DocumentImportCommandHandlerTest {

    @Mock
    private DocumentDomainService documentDomainService;

    @Mock
    private DocumentGateway documentGateway;

    private DocumentImportCmdExe executor;

    @BeforeEach
    void setUp() {
        executor = new DocumentImportCmdExe(documentDomainService, documentGateway);
    }

    @Test
    @DisplayName("正常导入流程 - Cmd 经 CmdExe 处理后返回成功 CO")
    void testHandleNormalImport() {
        // given
        DocumentImportCmd cmd = new DocumentImportCmd();
        cmd.setContent("这是一段测试文档内容，用于验证文档导入流程。");
        cmd.setTitle("测试文档");
        cmd.setFormat("markdown");

        when(documentDomainService.processAndStore(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(3);

        // when
        DocumentImportCO response = executor.execute(cmd);

        // then
        assertNotNull(response);
        assertEquals("success", response.getStatus());
        assertEquals(3, response.getChunks());
        assertNotNull(response.getDocumentId());
        assertFalse(response.getDocumentId().isEmpty());

        // 验证调用了领域服务和网关
        verify(documentDomainService, times(1)).processAndStore(
                eq("这是一段测试文档内容，用于验证文档导入流程。"),
                anyString(),
                eq("测试文档"),
                eq("markdown")
        );
        verify(documentGateway, times(1)).save(any());
    }

    @Test
    @DisplayName("documentId 使用 UUID 格式（32位无横线十六进制）")
    void testDocumentIdFormat() {
        // given
        DocumentImportCmd cmd = new DocumentImportCmd();
        cmd.setContent("测试内容");
        cmd.setTitle("标题");
        cmd.setFormat("txt");

        when(documentDomainService.processAndStore(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(1);

        // when
        DocumentImportCO response = executor.execute(cmd);

        // then
        String documentId = response.getDocumentId();
        assertNotNull(documentId);
        // UUID.randomUUID().toString().replace("-","") 产生32位十六进制字符串
        assertEquals(32, documentId.length());
        assertTrue(documentId.matches("[a-f0-9]{32}"));
    }

    @Test
    @DisplayName("异常处理 - 领域服务异常时返回 failed 状态")
    void testHandleException() {
        // given
        DocumentImportCmd cmd = new DocumentImportCmd();
        cmd.setContent("异常测试内容");
        cmd.setTitle("异常文档");
        cmd.setFormat("txt");

        when(documentDomainService.processAndStore(anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("向量数据库连接失败"));

        // when
        DocumentImportCO response = executor.execute(cmd);

        // then
        assertNotNull(response);
        assertEquals("failed", response.getStatus());
        assertEquals(0, response.getChunks());
        assertNotNull(response.getDocumentId());

        // 即使失败，仍然会保存到网关
        verify(documentGateway, times(1)).save(any());
    }

    @Test
    @DisplayName("title 为空时使用默认值 untitled")
    void testDefaultTitle() {
        // given
        DocumentImportCmd cmd = new DocumentImportCmd();
        cmd.setContent("无标题测试");
        cmd.setTitle(null);
        cmd.setFormat("txt");

        when(documentDomainService.processAndStore(anyString(), anyString(), eq("untitled"), eq("txt")))
                .thenReturn(1);

        // when
        DocumentImportCO response = executor.execute(cmd);

        // then
        assertEquals("success", response.getStatus());
        verify(documentDomainService).processAndStore(anyString(), anyString(), eq("untitled"), eq("txt"));
    }

    @Test
    @DisplayName("format 为空时使用默认值 txt")
    void testDefaultFormat() {
        // given
        DocumentImportCmd cmd = new DocumentImportCmd();
        cmd.setContent("无格式测试");
        cmd.setTitle("标题");
        cmd.setFormat(null);

        when(documentDomainService.processAndStore(anyString(), anyString(), eq("标题"), eq("txt")))
                .thenReturn(2);

        // when
        DocumentImportCO response = executor.execute(cmd);

        // then
        assertEquals("success", response.getStatus());
        verify(documentDomainService).processAndStore(anyString(), anyString(), eq("标题"), eq("txt"));
    }

    @Test
    @DisplayName("每次调用生成不同的 documentId")
    void testUniqueDocumentId() {
        // given
        DocumentImportCmd cmd = new DocumentImportCmd();
        cmd.setContent("重复测试内容");
        cmd.setTitle("标题");
        cmd.setFormat("txt");

        when(documentDomainService.processAndStore(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(1);

        // when
        DocumentImportCO response1 = executor.execute(cmd);
        DocumentImportCO response2 = executor.execute(cmd);

        // then
        assertNotEquals(response1.getDocumentId(), response2.getDocumentId());
    }
}
