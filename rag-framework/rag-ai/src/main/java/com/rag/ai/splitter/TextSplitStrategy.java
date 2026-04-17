package com.rag.ai.splitter;

import java.util.List;

/**
 * 文本切片策略接口
 * <p>
 * 注：rag-ai 模块不依赖 rag-rag，因此使用基础类型参数而非 RagProperties.Splitter
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public interface TextSplitStrategy {

    /** 获取策略模式 */
    SplitMode getMode();

    /**
     * 执行文本切片
     *
     * @param text            待切分文本
     * @param targetChunkSize 目标切片大小（字符数）
     * @param maxChunkSize    最大切片大小（字符数）
     * @param minChunkSize    最小切片大小（字符数），仅部分策略使用
     * @param overlapSize     切片重叠大小（字符数）
     * @return 切分后的文本列表
     */
    List<String> split(String text, int targetChunkSize, int maxChunkSize, int minChunkSize, int overlapSize);
}
