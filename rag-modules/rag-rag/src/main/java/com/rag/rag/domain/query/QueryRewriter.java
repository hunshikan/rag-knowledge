package com.rag.rag.domain.query;

import com.rag.rag.infrastructure.config.RagProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * RAG 链路第1步：Query 改写
 * 将用户口语化问题改写为更清晰、更适合知识库检索的标准查询，提升召回率
 * 示例："这个规范怎么配" → "该规范的配置步骤与参数说明"
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QueryRewriter {

    private final ChatModel chatModel;
    private final RagProperties ragProperties;

    /**
     * 改写用户查询
     *
     * @param originalQuery 原始用户输入
     * @return 改写后的标准查询词
     */
    public String rewrite(String originalQuery) {
        if (!ragProperties.getQueryRewrite().isEnabled()) {
            log.debug("Query改写未启用，返回原始查询: {}", originalQuery);
            return originalQuery;
        }

        if (originalQuery == null || originalQuery.length() <= ragProperties.getQueryRewrite().getMinLength()) {
            log.debug("查询过短，跳过改写: {}", originalQuery);
            return originalQuery;
        }

        try {
            String prompt = loadPromptTemplate("query_rewrite")
                    .replace("{{question}}", originalQuery);

            String rewritten = chatModel.call(prompt).trim();

            if (rewritten.length() > ragProperties.getQueryRewrite().getMaxLength()) {
                rewritten = rewritten.substring(0, ragProperties.getQueryRewrite().getMaxLength());
            }

            log.info("Query改写: [{}] → [{}]", originalQuery, rewritten);
            return rewritten;

        } catch (Exception e) {
            log.warn("Query改写失败，使用原始查询: {}", e.getMessage());
            return originalQuery;
        }
    }

    private String loadPromptTemplate(String name) {
        try {
            ClassPathResource resource = new ClassPathResource("prompts/" + name + ".txt");
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("加载Prompt模板失败 [file=prompts/{}.txt], 使用默认模板, error={}", name, e.getMessage());
            return "{{question}}";
        }
    }
}
