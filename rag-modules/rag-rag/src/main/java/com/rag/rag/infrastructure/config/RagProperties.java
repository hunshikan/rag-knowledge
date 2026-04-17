package com.rag.rag.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * RAG 系统核心配置
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@Component
@ConfigurationProperties(prefix = "rag")
public class RagProperties {

    /** 文本切片配置 */
    private Splitter splitter = new Splitter();

    /** 检索配置 */
    private Retrieval retrieval = new Retrieval();

    /** 重排序配置 */
    private Rerank rerank = new Rerank();

    /** 上下文压缩配置 */
    private ContextCompression contextCompression = new ContextCompression();

    /** 查询改写配置 */
    private QueryRewrite queryRewrite = new QueryRewrite();

    /**
     * 文本切片配置
     */
    @Data
    public static class Splitter {
        /** 切片模式: recursive / structure_aware */
        private String mode = "recursive";

        /** 最小切片大小（字符数）- 结构感知模式使用 */
        private int minChunkSize = 200;

        /** 目标切片大小（字符数） */
        private int targetChunkSize = 400;

        /** 最大切片大小（字符数） */
        private int maxChunkSize = 600;

        /** 切片重叠大小（字符数） */
        private int overlapSize = 50;

        /** 是否启用内容类型检测 */
        private boolean contentTypeDetection = true;
    }

    /**
     * 检索配置
     */
    @Data
    public static class Retrieval {
        /** 检索模式（vector/hybrid） */
        private String mode = "hybrid";

        /** 向量检索召回数量 */
        private int vectorTopK = 10;

        /** 关键词检索召回数量 */
        private int keywordTopK = 10;

        /** 融合后最终返回数量 */
        private int finalTopK = 5;

        /** RRF 融合常数（值越大排名差异影响越小） */
        private int rrfK = 60;
    }

    /**
     * 重排序配置
     */
    @Data
    public static class Rerank {
        /** 是否启用重排序 */
        private boolean enabled = true;

        /** 重排序后保留数量 */
        private int topK = 5;

        /** 文档最大字符数 */
        private int docMaxChars = 500;

        /** 重排序模型名称 */
        private String model = "gte-rerank";

        /** 重排序 API 地址 */
        private String apiUrl = "";
    }

    /**
     * 上下文压缩配置
     */
    @Data
    public static class ContextCompression {
        /** 是否启用上下文压缩 */
        private boolean enabled = true;

        /** 压缩后最大 token 数 */
        private int maxTokens = 3000;

        /** 单个切片最大字符数 */
        private int chunkMaxChars = 800;

        /** 去重比较前缀长度 */
        private int dedupPrefixLength = 100;
    }

    /**
     * 查询改写配置
     */
    @Data
    public static class QueryRewrite {
        /** 是否启用查询改写 */
        private boolean enabled = true;

        /** 触发改写的最小查询长度 */
        private int minLength = 10;

        /** 改写后最大查询长度 */
        private int maxLength = 200;
    }
}
