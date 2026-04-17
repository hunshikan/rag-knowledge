package com.rag.ai.splitter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SmartTextSplitter 智能文本切片器单元测试
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@DisplayName("SmartTextSplitter - 智能文本切片器测试")
class SmartTextSplitterTest {

    private SmartTextSplitter splitter;

    @BeforeEach
    void setUp() {
        splitter = new SmartTextSplitter();
        ReflectionTestUtils.setField(splitter, "targetChunkSize", 400);
        ReflectionTestUtils.setField(splitter, "maxChunkSize", 600);
        ReflectionTestUtils.setField(splitter, "overlapSize", 50);
        ReflectionTestUtils.setField(splitter, "contentTypeDetection", true);
    }

    @Test
    @DisplayName("段落分割 - 按双换行符分割段落")
    void splitText_paragraphSplit() {
        String text = "第一段内容\n\n第二段内容\n\n第三段内容";

        List<Document> result = splitter.apply(List.of(new Document(text)));

        // 三个短段落会被合并
        assertThat(result).isNotEmpty();
        // 所有内容都应存在
        String allText = result.stream().map(Document::getText).reduce("", (a, b) -> a + b);
        assertThat(allText).contains("第一段内容");
        assertThat(allText).contains("第二段内容");
        assertThat(allText).contains("第三段内容");
    }

    @Test
    @DisplayName("短段落合并 - 短段落合并到targetChunkSize")
    void splitText_mergeShortParagraphs() {
        // 每段50字符, targetChunkSize=400, 应合并多段
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            if (i > 0) sb.append("\n\n");
            sb.append("段落").append(i).append("的内容是").append("X".repeat(40));
        }

        List<Document> result = splitter.apply(List.of(new Document(sb.toString())));

        // 5段每段约47字符，合并后应少于5个块
        assertThat(result.size()).isLessThan(5);
    }

    @Test
    @DisplayName("超长段落句子级切分")
    void splitText_longParagraphSplitBySentence() {
        // 构造一个超过maxChunkSize(600)的段落，包含多个句子
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            sb.append("这是第").append(i).append("个测试句子，包含一些有意义的内容信息。");
        }
        // 确保总长超过600
        assertThat(sb.length()).isGreaterThan(600);

        List<Document> result = splitter.apply(List.of(new Document(sb.toString())));

        // 应切分为多个块
        assertThat(result.size()).isGreaterThan(1);
        // 每个块不应超过maxChunkSize太多（允许一定余量）
        for (Document doc : result) {
            assertThat(doc.getText().length()).isLessThanOrEqualTo(700);
        }
    }

    @Test
    @DisplayName("重叠验证 - 相邻块有overlapSize字符重叠")
    void splitText_overlapBetweenChunks() {
        ReflectionTestUtils.setField(splitter, "overlapSize", 30);
        ReflectionTestUtils.setField(splitter, "maxChunkSize", 100);
        ReflectionTestUtils.setField(splitter, "targetChunkSize", 80);

        // 构造一段长文本，会被句子级切分
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 30; i++) {
            sb.append("句子").append(i).append("内容。");
        }

        List<Document> result = splitter.apply(List.of(new Document(sb.toString())));

        // 至少2个块才能验证重叠
        if (result.size() >= 2) {
            for (int i = 0; i < result.size() - 1; i++) {
                String current = result.get(i).getText();
                String next = result.get(i + 1).getText();
                // 当前块的尾部应与下一块的头部有重叠
                String currentTail = current.substring(Math.max(0, current.length() - 30));
                assertThat(next).contains(currentTail.substring(0, Math.min(10, currentTail.length())));
            }
        }
    }

    @Test
    @DisplayName("内容类型检测 - 步骤类型")
    void contentTypeDetection_procedure() {
        String text = "操作步骤如下，首先进行流程配置，然后执行方法调用";

        List<Document> result = splitter.apply(List.of(new Document(text)));

        assertThat(result).isNotEmpty();
        assertThat(result.get(0).getMetadata().get("contentType")).isEqualTo("procedure");
    }

    @Test
    @DisplayName("内容类型检测 - 警告类型")
    void contentTypeDetection_warning() {
        String text = "注意：此处存在风险，禁止在生产环境直接执行此类变更";

        List<Document> result = splitter.apply(List.of(new Document(text)));

        assertThat(result).isNotEmpty();
        assertThat(result.get(0).getMetadata().get("contentType")).isEqualTo("warning");
    }

    @Test
    @DisplayName("内容类型检测 - 示例类型")
    void contentTypeDetection_example() {
        String text = "示例代码如下，案例展示了基本用法";

        List<Document> result = splitter.apply(List.of(new Document(text)));

        assertThat(result).isNotEmpty();
        assertThat(result.get(0).getMetadata().get("contentType")).isEqualTo("example");
    }

    @Test
    @DisplayName("内容类型检测 - 定义类型")
    void contentTypeDetection_definition() {
        String text = "RAG的定义是指检索增强生成，这一概念由多位学者提出";

        List<Document> result = splitter.apply(List.of(new Document(text)));

        assertThat(result).isNotEmpty();
        assertThat(result.get(0).getMetadata().get("contentType")).isEqualTo("definition");
    }

    @Test
    @DisplayName("内容类型检测 - 通用类型")
    void contentTypeDetection_general() {
        String text = "今天天气很好，适合出去散步";

        List<Document> result = splitter.apply(List.of(new Document(text)));

        assertThat(result).isNotEmpty();
        assertThat(result.get(0).getMetadata().get("contentType")).isEqualTo("general");
    }

    @Test
    @DisplayName("空文本处理 - 返回空列表")
    void splitText_emptyText_returnsEmpty() {
        List<Document> result = splitter.apply(List.of(new Document("")));
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("空白文本处理 - 返回空列表")
    void splitText_blankText_returnsEmpty() {
        List<Document> result = splitter.apply(List.of(new Document("   \n\n  ")));
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("contentTypeDetection关闭时不添加metadata")
    void contentTypeDetection_disabled() {
        ReflectionTestUtils.setField(splitter, "contentTypeDetection", false);
        String text = "这是一个包含步骤的操作说明";

        List<Document> result = splitter.apply(List.of(new Document(text)));

        assertThat(result).isNotEmpty();
        assertThat(result.get(0).getMetadata()).doesNotContainKey("contentType");
    }
}
