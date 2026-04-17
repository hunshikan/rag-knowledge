package com.rag.ai.splitter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 智能文本切片器（委托模式）
 *
 * 通过 TextSplitterFactory 选择具体策略（recursive / structure_aware），
 * 保持 Spring AI TextSplitter 接口兼容。
 *
 * 附加能力：内容类型检测（contentType metadata）
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
public class SmartTextSplitter extends TextSplitter {

    private final TextSplitterFactory splitterFactory;

    @Value("${rag.splitter.mode:recursive}")
    private String splitMode;

    @Value("${rag.splitter.target-chunk-size:400}")
    private int targetChunkSize;

    @Value("${rag.splitter.max-chunk-size:600}")
    private int maxChunkSize;

    @Value("${rag.splitter.min-chunk-size:200}")
    private int minChunkSize;

    @Value("${rag.splitter.overlap-size:50}")
    private int overlapSize;

    @Value("${rag.splitter.content-type-detection:true}")
    private boolean contentTypeDetection;

    public SmartTextSplitter(TextSplitterFactory splitterFactory) {
        this.splitterFactory = splitterFactory;
    }

    @Override
    protected List<String> splitText(String text) {
        if (text == null || text.isBlank()) {
            return Collections.emptyList();
        }

        TextSplitStrategy strategy = splitterFactory.getStrategy(splitMode);

        List<String> chunks = strategy.split(text,
                targetChunkSize,
                maxChunkSize,
                minChunkSize,
                overlapSize);

        logSplitStatistics(chunks, splitMode);
        return chunks;
    }

    /**
     * 重写 apply：在父类切分完成后添加内容类型检测
     */
    @Override
    public List<Document> apply(List<Document> documents) {
        List<Document> result = super.apply(documents);
        if (contentTypeDetection) {
            Map<String, Integer> typeDist = new HashMap<>();
            result.forEach(doc -> {
                String type = detectContentType(doc.getText());
                doc.getMetadata().put("contentType", type);
                typeDist.merge(type, 1, Integer::sum);
            });
            log.info("内容类型检测完成，分布: {}", typeDist);
        }
        return result;
    }

    /**
     * 检测文本内容类型
     */
    private String detectContentType(String text) {
        if (text == null || text.isEmpty()) {
            return "general";
        }
        if (text.contains("步骤") || text.contains("流程") || text.contains("方法") || text.contains("操作")) {
            return "procedure";
        } else if (text.contains("注意") || text.contains("风险") || text.contains("禁止") || text.contains("警告")) {
            return "warning";
        } else if (text.contains("示例") || text.contains("案例") || text.contains("例如")) {
            return "example";
        } else if (text.contains("定义") || text.contains("概念") || text.contains("是指")) {
            return "definition";
        }
        return "general";
    }

    private void logSplitStatistics(List<String> chunks, String mode) {
        if (chunks.isEmpty()) {
            log.info("文本切分完成: mode={}, 总块数=0", mode);
            return;
        }
        int totalSize = chunks.stream().mapToInt(String::length).sum();
        double avgSize = (double) totalSize / chunks.size();
        log.info("文本切分完成: mode={}, 总块数={}, 平均块大小={}", mode, chunks.size(), String.format("%.1f", avgSize));
    }
}
