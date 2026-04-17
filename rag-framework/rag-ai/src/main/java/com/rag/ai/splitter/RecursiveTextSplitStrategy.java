package com.rag.ai.splitter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 多层级递归文本切片策略
 *
 * 切分策略（3层递归）：
 * 1. 段落分割：按 \n\n 分割
 * 2. 段落合并：短段落合并至目标大小
 * 3. 句子级切分+重叠：超长块按中英文句子边界切分，相邻块保留重叠
 *
 * 增强
 * - URL 断行修复
 * - CJK 中文词软换行修复
 * - 列表项保护
 * - 多优先级边界识别（换行 > 中文句末 > 英文句末）
 * - 重叠回退距离受限，防止高度重复
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
public class RecursiveTextSplitStrategy implements TextSplitStrategy {

    @Override
    public SplitMode getMode() {
        return SplitMode.RECURSIVE;
    }

    @Override
    public List<String> split(String text, int targetChunkSize, int maxChunkSize, int minChunkSize, int overlapSize) {
        if (text == null || text.isBlank()) {
            return Collections.emptyList();
        }

        // 预处理
        text = normalizeText(text);

        // 第1层：段落分割
        List<String> paragraphs = splitByParagraph(text);
        // 第2层：段落合并
        List<String> merged = mergeParagraphs(paragraphs, targetChunkSize, maxChunkSize);
        // 第3层：超长块句子级切分+重叠
        List<String> chunks = splitLongChunks(merged, maxChunkSize, overlapSize);

        return chunks;
    }

    // ======================== 增强的文本规范化 ========================

    /**
     * 预处理文本：
     * - 统一换行符、压缩多余空行
     * - URL 断行修复
     * - CJK 中文词软换行修复
     * - 列表项保护（不误吞）
     */
    private String normalizeText(String text) {
        if (text == null || text.isEmpty()) return text;

        // 基础处理
        String src = text.replace("\r\n", "\n").replace("\r", "\n");
        src = src.replace("\u3000", "  "); // 全角空格

        StringBuilder out = new StringBuilder(src.length());
        boolean inUrl = false;

        for (int i = 0; i < src.length(); i++) {
            if (!inUrl && looksLikeUrlStart(src, i)) {
                inUrl = true;
            }

            char c = src.charAt(i);

            if (inUrl) {
                if (Character.isWhitespace(c)) {
                    int j = i;
                    boolean sawNewline = false;
                    while (j < src.length() && Character.isWhitespace(src.charAt(j))) {
                        if (src.charAt(j) == '\n') sawNewline = true;
                        j++;
                    }
                    char prev = (i > 0) ? src.charAt(i - 1) : 0;
                    char next = (j < src.length()) ? src.charAt(j) : 0;

                    if (sawNewline && next != 0 && shouldJoinBrokenUrl(prev, next, src, j)) {
                        i = j - 1;
                        continue;
                    }
                    out.append(src, i, j);
                    inUrl = false;
                    i = j - 1;
                    continue;
                }
                out.append(c);
                if (!isUrlChar(c)) {
                    inUrl = false;
                }
                continue;
            }

            // 非 URL：修复 CJK 词中间软换行
            if (c == '\n') {
                char prev = (i > 0) ? src.charAt(i - 1) : 0;
                char next = (i + 1 < src.length()) ? src.charAt(i + 1) : 0;
                if (isCjkChar(prev) && isCjkChar(next)) {
                    continue; // 跳过中文词中间的换行
                }
                out.append('\n');
                continue;
            }
            out.append(c);
        }

        // 压缩多余空行
        return out.toString().replaceAll("\n{3,}", "\n\n");
    }

    // --- URL 相关辅助方法---

    private boolean looksLikeUrlStart(String s, int i) {
        return s.startsWith("http://", i) || s.startsWith("https://", i);
    }

    private boolean shouldJoinBrokenUrl(char prev, char next, String s, int nextIndex) {
        if (isListItemStart(s, nextIndex)) return false;
        if (prev == '.' && Character.isLetter(next)) return true;
        if (prev == '/' || prev == '?' || prev == '&' || prev == '='
                || prev == '#' || prev == '%' || prev == '-' || prev == '_'
                || prev == ':') return true;
        if (next == '/' || next == '?' || next == '&' || next == '=' || next == '#') return true;
        return false;
    }

    private boolean isListItemStart(String s, int i) {
        int p = i;
        while (p < s.length() && (s.charAt(p) == ' ' || s.charAt(p) == '\t')) p++;
        int start = p;
        while (p < s.length() && Character.isDigit(s.charAt(p))) p++;
        if (p == start) return false;
        return p < s.length() && (s.charAt(p) == '.' || s.charAt(p) == '）' || s.charAt(p) == ')');
    }

    private boolean isUrlChar(char c) {
        if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) return true;
        return "-._~:/?#[]@!$&'()*+,;=%".indexOf(c) >= 0;
    }

    // --- CJK 相关辅助方法 ---

    private boolean isCjkChar(char c) {
        if (c == 0 || Character.isWhitespace(c)) return false;
        Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
        if (block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
                || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_B
                || block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS) {
            // 排除 CJK 标点
            return !isCjkPunctuation(c);
        }
        return false;
    }

    private boolean isCjkPunctuation(char c) {
        return "。，、；：！？（）【】《》\u201C\u201D\u2018\u2019".indexOf(c) >= 0;
    }

    // ======================== 段落分割与合并（保留现有逻辑）========================

    private List<String> splitByParagraph(String text) {
        String[] parts = text.split("\n\n");
        List<String> paragraphs = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                paragraphs.add(trimmed);
            }
        }
        return paragraphs;
    }

    private List<String> mergeParagraphs(List<String> paragraphs, int targetChunkSize, int maxChunkSize) {
        List<String> result = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();

        for (String para : paragraphs) {
            if (buffer.length() + para.length() <= targetChunkSize) {
                if (!buffer.isEmpty()) {
                    buffer.append("\n\n");
                }
                buffer.append(para);
            } else {
                if (!buffer.isEmpty()) {
                    result.add(buffer.toString());
                    buffer.setLength(0);
                }
                if (para.length() <= maxChunkSize) {
                    buffer.append(para);
                } else {
                    result.add(para);
                }
            }
        }
        if (!buffer.isEmpty()) {
            result.add(buffer.toString());
        }
        return result;
    }

    // ======================== 增强的句子级切分 ========================

    private List<String> splitLongChunks(List<String> chunks, int maxChunkSize, int overlapSize) {
        List<String> result = new ArrayList<>();
        for (String chunk : chunks) {
            if (chunk.length() <= maxChunkSize) {
                result.add(chunk);
            } else {
                result.addAll(splitBySentenceEnhanced(chunk, maxChunkSize, overlapSize));
            }
        }
        return result;
    }

    /**
     * 增强的句子级切分
     * - 多优先级边界：换行 > 中文句末标点 > 英文句末标点（后跟空白）
     * - 重叠回退距离受限于 overlap，防止高度重复
     */
    private List<String> splitBySentenceEnhanced(String text, int maxChunkSize, int overlapSize) {
        List<String> chunks = new ArrayList<>();
        int len = text.length();
        int start = 0;

        while (start < len) {
            int targetEnd = Math.min(start + maxChunkSize, len);

            if (targetEnd >= len) {
                // 最后一段，直接取完
                String remaining = text.substring(start).trim();
                if (!remaining.isEmpty()) {
                    chunks.add(remaining);
                }
                break;
            }

            // 在 targetEnd 附近寻找最佳边界（向前回退，距离受限于 overlap）
            int end = adjustToBoundary(text, start, targetEnd, overlapSize);

            // 强制推进，避免死循环
            if (end <= start) {
                end = targetEnd;
            }

            String content = text.substring(start, end).trim();
            if (!content.isEmpty()) {
                chunks.add(content);
            }

            // 下一段起点：回退 overlap 产生重叠
            int nextStart = Math.max(start + 1, end - overlapSize);
            if (nextStart <= start) nextStart = end;
            start = nextStart;
        }

        return chunks;
    }

    /**
     * 多优先级边界调整
     * 回退距离 <= overlap，避免 chunk 高度重复
     */
    private int adjustToBoundary(String text, int start, int targetEnd, int overlap) {
        if (targetEnd <= start) return targetEnd;

        int maxLookback = Math.min(overlap > 0 ? overlap : 50, targetEnd - start);
        if (maxLookback <= 0) return targetEnd;

        // 1) 换行符
        for (int i = 0; i <= maxLookback; i++) {
            int pos = targetEnd - i - 1;
            if (pos <= start) break;
            if (text.charAt(pos) == '\n') return pos + 1;
        }

        // 2) 中文句末标点
        for (int i = 0; i <= maxLookback; i++) {
            int pos = targetEnd - i - 1;
            if (pos <= start) break;
            char c = text.charAt(pos);
            if (c == '。' || c == '！' || c == '？' || c == '；') return pos + 1;
        }

        // 3) 英文句末标点（后面必须是空白或结束）
        for (int i = 0; i <= maxLookback; i++) {
            int pos = targetEnd - i - 1;
            if (pos <= start) break;
            char c = text.charAt(pos);
            if (c == '.' || c == '!' || c == '?') {
                int next = pos + 1;
                if (next >= text.length() || Character.isWhitespace(text.charAt(next))) {
                    return next;
                }
            }
        }

        return targetEnd;
    }
}
