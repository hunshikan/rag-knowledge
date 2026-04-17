package com.rag.ai.vectorstore;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 向量数据库适配器工厂
 * 根据配置选择对应的向量数据库适配器
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VectorStoreAdapterFactory {

    private final List<VectorStoreAdapter> adapters;

    @Value("${rag.vectorstore.type:redis}")
    private String vectorStoreType;

    private Map<String, VectorStoreAdapter> adapterMap;

    @PostConstruct
    public void init() {
        adapterMap = adapters.stream()
                .collect(Collectors.toMap(VectorStoreAdapter::getType, Function.identity()));
        log.info("已注册的向量数据库适配器: {}", adapterMap.keySet());
    }

    /**
     * 获取默认适配器（根据配置）
     *
     * @return 默认的向量数据库适配器
     */
    public VectorStoreAdapter getAdapter() {
        return getAdapter(vectorStoreType);
    }

    /**
     * 根据类型获取适配器
     *
     * @param type 适配器类型
     * @return 对应类型的向量数据库适配器
     */
    public VectorStoreAdapter getAdapter(String type) {
        log.debug("请求获取向量数据库适配器, type={}, 可用类型: {}", type, adapterMap.keySet());
        VectorStoreAdapter adapter = adapterMap.get(type);
        if (adapter == null) {
            throw new IllegalArgumentException(
                    "未找到类型为 [" + type + "] 的向量数据库适配器，可用类型: " + adapterMap.keySet());
        }
        log.debug("已选择向量数据库适配器: {}", type);
        return adapter;
    }
}
