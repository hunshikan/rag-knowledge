package com.rag.ai.splitter;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 文本切片策略工厂
 * 自动注册所有 TextSplitStrategy 实现，根据 SplitMode 选择策略
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TextSplitterFactory {

    private final List<TextSplitStrategy> strategies;
    private Map<SplitMode, TextSplitStrategy> strategyMap;

    @PostConstruct
    public void init() {
        strategyMap = new EnumMap<>(SplitMode.class);
        strategies.forEach(s -> {
            TextSplitStrategy old = strategyMap.put(s.getMode(), s);
            if (old != null) {
                throw new IllegalStateException(
                        "Duplicate TextSplitStrategy for mode: " + s.getMode()
                                + " (" + old.getClass().getName() + " vs " + s.getClass().getName() + ")");
            }
        });
        log.info("文本切片策略工厂初始化完成，已注册策略: {}", strategyMap.keySet());
    }

    /**
     * 根据模式获取策略
     */
    public TextSplitStrategy getStrategy(SplitMode mode) {
        TextSplitStrategy strategy = strategyMap.get(mode);
        if (strategy == null) {
            throw new IllegalArgumentException("未找到切片策略: " + mode);
        }
        return strategy;
    }

    /**
     * 根据模式字符串获取策略
     */
    public TextSplitStrategy getStrategy(String mode) {
        return getStrategy(SplitMode.fromValue(mode));
    }
}
