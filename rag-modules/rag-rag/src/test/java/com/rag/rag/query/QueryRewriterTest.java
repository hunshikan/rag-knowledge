package com.rag.rag.query;

import com.rag.rag.infrastructure.config.RagProperties;
import com.rag.rag.domain.query.QueryRewriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ChatModel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 查询改写器单元测试，验证各场景下的改写逻辑与降级策略
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("QueryRewriter - 查询改写测试")
class QueryRewriterTest {

    @Mock
    private ChatModel chatModel;

    @Mock
    private RagProperties ragProperties;

    @InjectMocks
    private QueryRewriter queryRewriter;

    private RagProperties.QueryRewrite queryRewriteConfig;

    @BeforeEach
    void setUp() {
        queryRewriteConfig = new RagProperties.QueryRewrite();
        queryRewriteConfig.setEnabled(true);
        queryRewriteConfig.setMinLength(10);
        queryRewriteConfig.setMaxLength(200);
        when(ragProperties.getQueryRewrite()).thenReturn(queryRewriteConfig);
    }

    @Test
    @DisplayName("短查询跳过改写 - 长度<=minLength直接返回原查询")
    void rewrite_shortQuery_skipped() {
        String shortQuery = "短查询";  // 3个字符 <= 10

        String result = queryRewriter.rewrite(shortQuery);

        assertThat(result).isEqualTo(shortQuery);
        verify(chatModel, never()).call(anyString());
    }

    @Test
    @DisplayName("短查询跳过改写 - 刚好等于minLength")
    void rewrite_exactMinLength_skipped() {
        String query = "A".repeat(10);  // 恰好 10 个字符

        String result = queryRewriter.rewrite(query);

        assertThat(result).isEqualTo(query);
        verify(chatModel, never()).call(anyString());
    }

    @Test
    @DisplayName("null查询跳过改写")
    void rewrite_nullQuery_skipped() {
        String result = queryRewriter.rewrite(null);

        assertThat(result).isNull();
        verify(chatModel, never()).call(anyString());
    }

    @Test
    @DisplayName("正常改写 - ChatModel返回改写结果")
    void rewrite_normalQuery_rewritten() {
        String originalQuery = "这个规范应该怎么配置才能正常使用呢";
        String rewrittenQuery = "该规范的配置步骤与参数说明";

        when(chatModel.call(anyString())).thenReturn("  " + rewrittenQuery + "  ");

        String result = queryRewriter.rewrite(originalQuery);

        assertThat(result).isEqualTo(rewrittenQuery);
    }

    @Test
    @DisplayName("改写结果超长截断 - 截断到maxLength")
    void rewrite_longResult_truncated() {
        queryRewriteConfig.setMaxLength(20);
        String originalQuery = "这个规范应该怎么配置才能正常使用呢";
        String longResult = "A".repeat(50);

        when(chatModel.call(anyString())).thenReturn(longResult);

        String result = queryRewriter.rewrite(originalQuery);

        assertThat(result).hasSize(20);
    }

    @Test
    @DisplayName("异常降级 - ChatModel抛异常时返回原查询")
    void rewrite_chatModelException_fallbackToOriginal() {
        String originalQuery = "这个规范应该怎么配置才能正常使用呢";

        when(chatModel.call(anyString())).thenThrow(new RuntimeException("API调用失败"));

        String result = queryRewriter.rewrite(originalQuery);

        assertThat(result).isEqualTo(originalQuery);
    }

    @Test
    @DisplayName("enabled=false时直接返回原查询")
    void rewrite_disabled_returnsOriginal() {
        queryRewriteConfig.setEnabled(false);
        String originalQuery = "这个规范应该怎么配置才能正常使用呢";

        String result = queryRewriter.rewrite(originalQuery);

        assertThat(result).isEqualTo(originalQuery);
        verify(chatModel, never()).call(anyString());
    }
}
