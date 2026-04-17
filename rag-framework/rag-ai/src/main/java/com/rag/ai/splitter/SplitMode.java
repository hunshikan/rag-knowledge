package com.rag.ai.splitter;

import lombok.Getter;

/**
 * 文本切片模式枚举
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Getter
public enum SplitMode {
    /** 多层递归切片（默认） */
    RECURSIVE("recursive"),
    /** Markdown 结构感知切片 */
    STRUCTURE_AWARE("structure_aware");

    private final String value;

    SplitMode(String value) {
        this.value = value;
    }

    public static SplitMode fromValue(String value) {
        if (value == null) {
            return RECURSIVE;
        }
        String normalized = value.trim().toLowerCase().replace('-', '_');
        for (SplitMode mode : values()) {
            if (mode.value.equals(normalized) || mode.name().equalsIgnoreCase(normalized)) {
                return mode;
            }
        }
        return RECURSIVE;
    }
}
