package com.rag.ai.splitter;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Markdown 结构感知切片策略
 *
 * 特点：
 * - 绝不改写文本，只在"块"边界切分
 * - 块类型：Heading、CodeFence、Atomic（图片/链接）、Paragraph
 * - 通过 min/target/max 预算控制 chunk 大小
 * - 支持可选重叠
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
public class StructureAwareTextSplitStrategy implements TextSplitStrategy {

    private static final Pattern HEADING = Pattern.compile("^#{1,6}\\s+.*$");
    private static final Pattern CODE_FENCE = Pattern.compile("^```.*$");
    private static final Pattern ATOMIC_IMAGE = Pattern.compile("^!\\[[^]]*]\\([^)]+\\)(?:\\s*\"[^\"]*\")?\\s*$");
    private static final Pattern ATOMIC_LINK = Pattern.compile("^\\[[^]]+]\\([^)]+\\)\\s*$");

    @Override
    public SplitMode getMode() {
        return SplitMode.STRUCTURE_AWARE;
    }

    @Override
    public List<String> split(String text, int targetChunkSize, int maxChunkSize, int minChunkSize, int overlapSize) {
        if (text == null || text.isBlank()) {
            return Collections.emptyList();
        }

        // 统一换行符
        text = text.replace("\r\n", "\n").replace("\r", "\n");

        // 1) 扫描成块
        List<Block> blocks = segmentToBlocks(text);
        if (blocks.isEmpty()) {
            return List.of(text);
        }

        // 2) 打包成 chunk
        List<int[]> ranges = packBlocksToChunks(blocks, text.length(), minChunkSize, targetChunkSize, maxChunkSize);

        // 3) 物化为字符串列表（含可选重叠）
        return materialize(text, ranges, overlapSize);
    }

    // --- 核心数据结构 ---

    @Getter
    @ToString
    @AllArgsConstructor
    private static class Block {
        enum Kind { HEADING, CODE, ATOMIC, PARA }
        final Kind kind;
        final int start;
        final int end;
    }

    // --- 块扫描逻辑 ---

    private List<Block> segmentToBlocks(String text) {
        List<Block> blocks = new ArrayList<>();
        int n = text.length();
        int pos = 0;
        boolean inFence = false;
        int fenceStart = -1;
        boolean inPara = false;
        int paraStart = -1;

        while (pos < n) {
            int lineEnd = text.indexOf('\n', pos);
            if (lineEnd < 0) {
                lineEnd = n;
            }
            int lineEndNl = lineEnd < n && text.charAt(lineEnd) == '\n' ? lineEnd + 1 : lineEnd;
            String line = text.substring(pos, lineEnd);
            String trimmed = trimRight(line);

            if (!inFence && CODE_FENCE.matcher(trimmed).matches()) {
                if (inPara) {
                    blocks.add(new Block(Block.Kind.PARA, paraStart, pos));
                    inPara = false;
                }
                inFence = true;
                fenceStart = pos;
                pos = lineEndNl;
                continue;
            }

            if (inFence) {
                if (CODE_FENCE.matcher(trimmed).matches()) {
                    blocks.add(new Block(Block.Kind.CODE, fenceStart, lineEndNl));
                    inFence = false;
                }
                pos = lineEndNl;
                continue;
            }

            if (trimmed.isEmpty()) {
                if (inPara) {
                    blocks.add(new Block(Block.Kind.PARA, paraStart, pos));
                    inPara = false;
                }
                pos = lineEndNl;
                continue;
            }

            if (HEADING.matcher(trimmed).matches()) {
                if (inPara) {
                    blocks.add(new Block(Block.Kind.PARA, paraStart, pos));
                    inPara = false;
                }
                blocks.add(new Block(Block.Kind.HEADING, pos, lineEndNl));
                pos = lineEndNl;
                continue;
            }

            if (ATOMIC_IMAGE.matcher(trimmed).matches() || ATOMIC_LINK.matcher(trimmed).matches()) {
                if (inPara) {
                    blocks.add(new Block(Block.Kind.PARA, paraStart, pos));
                    inPara = false;
                }
                blocks.add(new Block(Block.Kind.ATOMIC, pos, lineEndNl));
                pos = lineEndNl;
                continue;
            }

            if (!inPara) {
                inPara = true;
                paraStart = pos;
            }
            pos = lineEndNl;
        }

        if (inFence) {
            blocks.add(new Block(Block.Kind.CODE, fenceStart, n));
        } else if (inPara) {
            blocks.add(new Block(Block.Kind.PARA, paraStart, n));
        }

        return coalesceTrailingBlanks(blocks, text);
    }

    private List<Block> coalesceTrailingBlanks(List<Block> blocks, String text) {
        if (blocks.isEmpty()) {
            return blocks;
        }
        List<Block> out = new ArrayList<>();
        Block prev = blocks.get(0);
        for (int i = 1; i < blocks.size(); i++) {
            Block cur = blocks.get(i);
            if (isAllBlank(text, prev.end, cur.start)) {
                prev = new Block(prev.kind, prev.start, cur.start);
            }
            out.add(prev);
            prev = cur;
        }
        out.add(prev);
        return out;
    }

    // --- 块打包逻辑 ---

    private List<int[]> packBlocksToChunks(List<Block> blocks, int textLen, int min, int target, int max) {
        List<int[]> ranges = new ArrayList<>();
        int i = 0;
        while (i < blocks.size()) {
            int chunkStart = blocks.get(i).start;
            int chunkEnd = blocks.get(i).end;
            int size = chunkEnd - chunkStart;
            int j = i + 1;
            while (j < blocks.size()) {
                Block b = blocks.get(j);
                int afterAdd = b.end - chunkStart;
                if (afterAdd <= max) {
                    chunkEnd = b.end;
                    size = afterAdd;
                    j++;
                } else {
                    if (size < min) {
                        chunkEnd = b.end;
                        size = afterAdd;
                        j++;
                    }
                    break;
                }
            }
            ranges.add(new int[]{chunkStart, chunkEnd});
            i = j;
        }

        // 最后一个 chunk 过小则合并到前一个
        if (ranges.size() >= 2) {
            int[] last = ranges.get(ranges.size() - 1);
            if (last[1] - last[0] < Math.min(min, target / 2)) {
                int[] prev = ranges.get(ranges.size() - 2);
                if (last[1] - prev[0] <= max * 2) {
                    prev[1] = last[1];
                    ranges.remove(ranges.size() - 1);
                }
            }
        }
        return ranges;
    }

    // --- 物化为字符串 ---

    private List<String> materialize(String text, List<int[]> ranges, int overlap) {
        if (ranges.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> out = new ArrayList<>();
        String prevTail = null;

        for (int[] range : ranges) {
            String body = text.substring(range[0], range[1]);
            if (overlap > 0 && prevTail != null && !prevTail.isEmpty()) {
                body = prevTail + body;
            }
            String trimmed = body.trim();
            if (!trimmed.isEmpty()) {
                out.add(trimmed);
            }
            if (overlap > 0) {
                String raw = text.substring(range[0], range[1]);
                prevTail = raw.length() <= overlap ? raw : raw.substring(raw.length() - overlap);
            }
        }
        return out;
    }

    // --- 工具方法 ---

    private String trimRight(String s) {
        int r = s.length();
        while (r > 0 && Character.isWhitespace(s.charAt(r - 1)) && s.charAt(r - 1) != '\n') {
            r--;
        }
        return s.substring(0, r);
    }

    private boolean isAllBlank(String s, int from, int to) {
        for (int i = from; i < to; i++) {
            char c = s.charAt(i);
            if (c != ' ' && c != '\t' && c != '\r' && c != '\n') {
                return false;
            }
        }
        return true;
    }
}
