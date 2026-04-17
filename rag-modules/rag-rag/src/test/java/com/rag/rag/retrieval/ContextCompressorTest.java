package com.rag.rag.retrieval;

import com.rag.rag.infrastructure.config.RagProperties;
import com.rag.rag.domain.retrieval.ContextCompressor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * 上下文压缩器单元测试，验证去重、截断、token总量控制等压缩策略
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ContextCompressor - 上下文压缩器测试")
class ContextCompressorTest {

    @Mock
    private RagProperties ragProperties;

    @InjectMocks
    private ContextCompressor contextCompressor;

    private RagProperties.ContextCompression compressionConfig;

    @BeforeEach
    void setUp() {
        compressionConfig = new RagProperties.ContextCompression();
        compressionConfig.setEnabled(true);
        compressionConfig.setDedupPrefixLength(100);
        compressionConfig.setChunkMaxChars(800);
        compressionConfig.setMaxTokens(3000);
        lenient().when(ragProperties.getContextCompression()).thenReturn(compressionConfig);
    }

    @Test
    @DisplayName("内容前缀去重 - 相同前缀的文档只保留第一条")
    void compress_deduplicateByPrefix() {
        String sharedPrefix = "A".repeat(100);
        Document doc1 = new Document("1", sharedPrefix + "后续内容不同A", Map.of());
        Document doc2 = new Document("2", sharedPrefix + "后续内容不同B", Map.of());
        Document doc3 = new Document("3", "完全不同的内容", Map.of());

        List<Document> result = contextCompressor.compress(List.of(doc1, doc2, doc3));

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo("1");
        assertThat(result.get(1).getId()).isEqualTo("3");
    }

    @Test
    @DisplayName("单文档截断 - 超过chunkMaxChars的文档被截断")
    void compress_truncateLongDocument() {
        compressionConfig.setChunkMaxChars(50);
        String longContent = "X".repeat(100);
        Document doc = new Document("1", longContent, Map.of());

        List<Document> result = contextCompressor.compress(List.of(doc));

        assertThat(result).hasSize(1);
        // 截断为50字符 + "…"
        assertThat(result.get(0).getText()).hasSize(51);
        assertThat(result.get(0).getText()).endsWith("…");
    }

    @Test
    @DisplayName("单文档截断 - 未超过限制的文档不被截断")
    void compress_shortDocumentNotTruncated() {
        compressionConfig.setChunkMaxChars(800);
        String content = "短内容";
        Document doc = new Document("1", content, Map.of());

        List<Document> result = contextCompressor.compress(List.of(doc));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getText()).isEqualTo(content);
    }

    @Test
    @DisplayName("token总量控制 - 超出maxTokens时停止添加")
    void compress_limitByMaxTokens() {
        compressionConfig.setMaxTokens(100);
        List<Document> docs = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            // 每个文档50字符 ≈ 50 tokens，内容不同以避免去重
            docs.add(new Document("doc" + i, "内容" + i + "A".repeat(46), Map.of()));
        }

        List<Document> result = contextCompressor.compress(docs);

        // maxTokens=100, 每个~50 tokens, 最多放2个
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("enabled=false时直接返回原列表")
    void compress_disabledReturnsOriginal() {
        compressionConfig.setEnabled(false);
        Document doc = new Document("1", "测试内容", Map.of());
        List<Document> input = List.of(doc);

        List<Document> result = contextCompressor.compress(input);

        assertThat(result).isSameAs(input);
    }

    @Test
    @DisplayName("空列表处理 - 返回空列表")
    void compress_emptyList_returnsEmpty() {
        List<Document> result = contextCompressor.compress(Collections.emptyList());
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("null输入处理 - 返回空列表")
    void compress_nullInput_returnsEmpty() {
        List<Document> result = contextCompressor.compress(null);
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("空白内容文档被过滤")
    void compress_blankContentFiltered() {
        Document blankDoc = new Document("1", "   ", Map.of());
        Document normalDoc = new Document("2", "正常内容", Map.of());

        List<Document> result = contextCompressor.compress(List.of(blankDoc, normalDoc));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo("2");
    }
}
