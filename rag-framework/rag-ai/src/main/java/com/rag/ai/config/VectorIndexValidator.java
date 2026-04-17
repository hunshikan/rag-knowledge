package com.rag.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import redis.clients.jedis.JedisPooled;

import java.util.List;
import java.util.Map;

/**
 * Redis 向量索引维度校验器
 * <p>
 * 在 RedisVectorStore Bean 创建之前校验已有索引的向量维度是否与当前嵌入模型一致。
 * 如果维度不匹配，自动删除旧索引，由后续 initializeSchema 重建新索引。
 * 防止嵌入模型变更后因维度不一致导致运行时报错：
 * "query vector blob size (N) does not match index's expected size (M)"
 * </p>
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
public class VectorIndexValidator {

    private VectorIndexValidator() {
        // 工具类，禁止实例化
    }

    /**
     * 校验 Redis 向量索引维度，如不匹配则自动删除旧索引
     *
     * @param jedisPooled    Jedis 客户端
     * @param embeddingModel 嵌入模型
     * @param indexName      Redis 索引名称
     */
    public static void validateAndReconcile(JedisPooled jedisPooled, EmbeddingModel embeddingModel, String indexName) {
        try {
            int currentDimension = resolveCurrentDimension(embeddingModel);
            log.info("当前嵌入模型维度: {}", currentDimension);

            int existingDimension = resolveIndexDimension(jedisPooled, indexName);

            if (existingDimension == -1) {
                log.info("Redis 索引 [{}] 不存在，将由 initializeSchema 自动创建", indexName);
                return;
            }

            log.info("Redis 索引 [{}] 现有维度: {}", indexName, existingDimension);

            if (existingDimension == currentDimension) {
                log.info("维度一致 ({}), 无需重建索引", currentDimension);
                return;
            }

            // 维度不匹配，删除旧索引
            log.warn("向量维度不匹配! 索引 [{}] 现有维度={}, 当前嵌入模型维度={}. 正在删除旧索引以便重建...",
                    indexName, existingDimension, currentDimension);
            jedisPooled.ftDropIndex(indexName);
            log.warn("已删除旧索引 [{}], initializeSchema 将自动创建维度为 {} 的新索引", indexName, currentDimension);

        } catch (Exception e) {
            log.warn("向量索引维度校验过程中发生异常，不阻止应用启动: {}", e.getMessage(), e);
        }
    }

    /**
     * 获取当前嵌入模型的向量维度
     */
    private static int resolveCurrentDimension(EmbeddingModel embeddingModel) {
        int dimension = embeddingModel.dimensions();
        if (dimension > 0) {
            return dimension;
        }
        // 兜底：通过嵌入测试文本获取维度
        float[] embedding = embeddingModel.embed("dimension-probe");
        return embedding.length;
    }

    /**
     * 从 Redis 索引信息中解析向量字段的维度
     *
     * @return 向量维度，索引不存在时返回 -1
     */
    private static int resolveIndexDimension(JedisPooled jedisPooled, String indexName) {
        Map<String, Object> info;
        try {
            info = jedisPooled.ftInfo(indexName);
        } catch (Exception e) {
            String message = e.getMessage();
            if (message != null && message.contains("Unknown index name")) {
                return -1;
            }
            throw e;
        }

        // ftInfo 返回的 attributes 是一个 List，每个元素描述一个索引字段
        Object attributesObj = info.get("attributes");
        if (!(attributesObj instanceof List<?> attributes)) {
            log.warn("无法从 FT.INFO 解析 attributes 字段，跳过维度校验");
            return -1;
        }

        for (Object attr : attributes) {
            if (!(attr instanceof Map<?, ?> attrMap)) {
                continue;
            }
            // 查找类型为 VECTOR 的字段
            Object type = attrMap.get("type");
            if (!"VECTOR".equalsIgnoreCase(String.valueOf(type))) {
                continue;
            }
            // 尝试从顶层属性中直接获取 DIM
            Integer dim = extractDim(attrMap);
            if (dim != null) {
                return dim;
            }
            // 尝试从嵌套的算法参数 map 中获取 DIM (部分 Jedis 版本结构不同)
            for (Object value : ((Map<?, ?>) attrMap).values()) {
                if (value instanceof Map<?, ?> nestedMap) {
                    dim = extractDim(nestedMap);
                    if (dim != null) {
                        return dim;
                    }
                }
            }
        }

        log.warn("未在索引 [{}] 中找到 VECTOR 类型字段的 DIM 属性，跳过维度校验", indexName);
        return -1;
    }

    /**
     * 从属性 Map 中提取 DIM 值
     */
    private static Integer extractDim(Map<?, ?> map) {
        // 尝试多种可能的 key: "DIM", "dim"
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if ("DIM".equalsIgnoreCase(String.valueOf(entry.getKey()))) {
                Object val = entry.getValue();
                if (val instanceof Number number) {
                    return number.intValue();
                }
                try {
                    return Integer.parseInt(String.valueOf(val));
                } catch (NumberFormatException ignored) {
                    // 忽略
                }
            }
        }
        return null;
    }
}
