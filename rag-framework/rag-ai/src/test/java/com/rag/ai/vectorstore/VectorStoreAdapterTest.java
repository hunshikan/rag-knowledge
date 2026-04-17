package com.rag.ai.vectorstore;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * 向量数据库适配器单元测试
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("VectorStoreAdapter 适配器模式测试")
class VectorStoreAdapterTest {

    @Mock
    private VectorStore vectorStore;

    private RedisVectorStoreAdapter redisVectorStoreAdapter;

    @BeforeEach
    void setUp() {
        redisVectorStoreAdapter = new RedisVectorStoreAdapter(vectorStore);
    }

    // ==================== RedisVectorStoreAdapter 测试 ====================

    @Test
    @DisplayName("addDocuments - 正常添加文档到 Redis 向量数据库")
    void testAddDocuments() {
        // given
        Document doc1 = new Document("文档内容1", Map.of("title", "测试文档1"));
        Document doc2 = new Document("文档内容2", Map.of("title", "测试文档2"));
        List<Document> documents = List.of(doc1, doc2);

        // when
        redisVectorStoreAdapter.addDocuments(documents);

        // then
        verify(vectorStore, times(1)).add(documents);
    }

    @Test
    @DisplayName("addDocuments - 添加空列表跳过操作")
    void testAddDocumentsEmptyList() {
        // given
        List<Document> emptyList = List.of();

        // when
        redisVectorStoreAdapter.addDocuments(emptyList);

        // then - 空列表应跳过，不调用 vectorStore
        verify(vectorStore, never()).add(any());
    }

    @Test
    @DisplayName("similaritySearch - 正常执行相似度搜索并返回结果")
    void testSimilaritySearch() {
        // given
        String query = "测试查询";
        int topK = 5;
        double threshold = 0.7;
        Document resultDoc = new Document("相关文档内容", Map.of("title", "匹配文档"));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(resultDoc));

        // when
        List<Document> results = redisVectorStoreAdapter.similaritySearch(query, topK, threshold);

        // then
        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("相关文档内容", results.get(0).getText());
        verify(vectorStore, times(1)).similaritySearch(any(SearchRequest.class));
    }

    @Test
    @DisplayName("similaritySearch - 无匹配结果返回空列表")
    void testSimilaritySearchNoResults() {
        // given
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        // when
        List<Document> results = redisVectorStoreAdapter.similaritySearch("无关查询", 3, 0.8);

        // then
        assertNotNull(results);
        assertTrue(results.isEmpty());
    }

    @Test
    @DisplayName("deleteDocuments - 批量删除向量数据")
    void testDeleteDocuments() {
        // given
        List<String> ids = List.of("chunk-1", "chunk-2", "chunk-3");

        // when
        redisVectorStoreAdapter.deleteDocuments(ids);

        // then
        verify(vectorStore, times(1)).delete(ids);
    }

    @Test
    @DisplayName("deleteDocuments - 空列表跳过删除操作")
    void testDeleteDocumentsEmptyList() {
        // given
        List<String> emptyList = List.of();

        // when
        redisVectorStoreAdapter.deleteDocuments(emptyList);

        // then - 空列表应跳过，不调用 vectorStore
        verify(vectorStore, never()).delete(anyList());
    }

    @Test
    @DisplayName("getType - 返回 redis 类型")
    void testGetType() {
        assertEquals("redis", redisVectorStoreAdapter.getType());
    }

    // ==================== VectorStoreAdapterFactory 测试 ====================

    @Test
    @DisplayName("VectorStoreAdapterFactory - 根据类型选择正确的适配器")
    void testFactoryGetAdapterByType() {
        // given
        VectorStoreAdapterFactory factory = new VectorStoreAdapterFactory(
                List.of(redisVectorStoreAdapter));
        factory.init();

        // when
        VectorStoreAdapter adapter = factory.getAdapter("redis");

        // then
        assertNotNull(adapter);
        assertSame(redisVectorStoreAdapter, adapter);
        assertEquals("redis", adapter.getType());
    }

    @Test
    @DisplayName("VectorStoreAdapterFactory - 请求不存在的类型抛出异常")
    void testFactoryGetAdapterUnknownType() {
        // given
        VectorStoreAdapterFactory factory = new VectorStoreAdapterFactory(
                List.of(redisVectorStoreAdapter));
        factory.init();

        // when & then
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> factory.getAdapter("milvus")
        );
        assertTrue(exception.getMessage().contains("milvus"));
    }

    @Test
    @DisplayName("VectorStoreAdapterFactory - 多个适配器注册后按类型正确返回")
    void testFactoryMultipleAdapters() {
        // given: 创建一个模拟的第二适配器
        VectorStoreAdapter mockAdapter = mock(VectorStoreAdapter.class);
        when(mockAdapter.getType()).thenReturn("milvus");

        VectorStoreAdapterFactory factory = new VectorStoreAdapterFactory(
                List.of(redisVectorStoreAdapter, mockAdapter));
        factory.init();

        // when
        VectorStoreAdapter redis = factory.getAdapter("redis");
        VectorStoreAdapter milvus = factory.getAdapter("milvus");

        // then
        assertSame(redisVectorStoreAdapter, redis);
        assertSame(mockAdapter, milvus);
    }
}
