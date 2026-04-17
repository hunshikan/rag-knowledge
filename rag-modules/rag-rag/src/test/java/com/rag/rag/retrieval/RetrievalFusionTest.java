package com.rag.rag.retrieval;

import com.rag.rag.infrastructure.config.RagProperties;
import com.rag.rag.domain.retrieval.RetrievalFusion;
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
 * RRF 检索融合算法单元测试，验证多路召回融合、评分计算和 TopK 截断
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RetrievalFusion - RRF 融合算法测试")
class RetrievalFusionTest {

    @Mock
    private RagProperties ragProperties;

    @InjectMocks
    private RetrievalFusion retrievalFusion;

    private RagProperties.Retrieval retrievalConfig;

    @BeforeEach
    void setUp() {
        retrievalConfig = new RagProperties.Retrieval();
        retrievalConfig.setRrfK(60);
        lenient().when(ragProperties.getRetrieval()).thenReturn(retrievalConfig);
    }

    @Test
    @DisplayName("RRF融合 - 两路结果正确融合并排序")
    void fuse_twoLists_correctRRFScoreAndOrder() {
        // 文档同时出现在两路中，得分应该更高
        Document docA = new Document("a", "文档A内容", Map.of());
        Document docB = new Document("b", "文档B内容", Map.of());
        Document docC = new Document("c", "文档C内容", Map.of());

        // 向量路: A(rank0), B(rank1)
        List<Document> vectorResults = List.of(docA, docB);
        // 关键词路: A(rank0), C(rank1)
        List<Document> keywordResults = List.of(docA, docC);

        List<Document> result = retrievalFusion.fuse(vectorResults, keywordResults, 10);

        assertThat(result).isNotEmpty();
        // A 同时出现在两路，RRF分数最高，应排第一
        assertThat(result.get(0).getId()).isEqualTo("a");
        assertThat(result.get(0).getMetadata().get("retrieval_source")).isEqualTo("HYBRID");

        // B 和 C 都只出现在一路中
        List<String> remainingIds = result.subList(1, result.size()).stream()
                .map(Document::getId).toList();
        assertThat(remainingIds).containsExactlyInAnyOrder("b", "c");
    }

    @Test
    @DisplayName("RRF融合 - 验证RRF分数计算公式")
    void fuse_verifyRRFScoreCalculation() {
        Document docA = new Document("a", "内容A", Map.of());
        List<Document> vectorResults = List.of(docA);
        List<Document> keywordResults = List.of(docA);

        List<Document> result = retrievalFusion.fuse(vectorResults, keywordResults, 10);

        // A在两路中都是rank=0，RRF = 1/(60+0+1) + 1/(60+0+1) = 2/61
        double expectedScore = 2.0 / 61;
        double actualScore = (double) result.get(0).getMetadata().get("rrf_score");
        assertThat(actualScore).isCloseTo(expectedScore, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    @DisplayName("RRF融合 - 空列表处理")
    void fuse_emptyLists_returnsEmpty() {
        List<Document> result = retrievalFusion.fuse(
                Collections.emptyList(), Collections.emptyList(), 5);
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("RRF融合 - 一路为空另一路有结果")
    void fuse_oneEmptyList_returnsOtherResults() {
        Document docA = new Document("a", "文档A", Map.of());
        Document docB = new Document("b", "文档B", Map.of());

        List<Document> result = retrievalFusion.fuse(
                List.of(docA, docB), Collections.emptyList(), 5);

        assertThat(result).hasSize(2);
        // 仅来自向量路
        assertThat(result.get(0).getMetadata().get("retrieval_source")).isEqualTo("VECTOR");
    }

    @Test
    @DisplayName("RRF融合 - 仅关键词路有结果")
    void fuse_onlyKeywordResults_markedAsKeyword() {
        Document docA = new Document("a", "文档A", Map.of());

        List<Document> result = retrievalFusion.fuse(
                Collections.emptyList(), List.of(docA), 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getMetadata().get("retrieval_source")).isEqualTo("KEYWORD");
    }

    @Test
    @DisplayName("RRF融合 - finalTopK截断")
    void fuse_topKTruncation() {
        List<Document> vectorResults = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            vectorResults.add(new Document("v" + i, "向量文档" + i, Map.of()));
        }
        List<Document> keywordResults = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            keywordResults.add(new Document("k" + i, "关键词文档" + i, Map.of()));
        }

        int topK = 3;
        List<Document> result = retrievalFusion.fuse(vectorResults, keywordResults, topK);

        assertThat(result).hasSize(topK);
    }
}
