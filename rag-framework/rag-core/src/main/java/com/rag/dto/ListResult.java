package com.rag.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 列表结果封装，支持带总数的集合数据返回
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@NoArgsConstructor(access = AccessLevel.PRIVATE)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ListResult<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 数据项集合.
     */
    private List<T> list;

    /**
     * 总数.
     */
    private long totalCount;


    /**
     * 构建空对象集合.
     * @param <T> 泛型
     * @return 空对象集合
     */
    public static <T> ListResult<T> empty() {
        return new ListResult<>(Collections.emptyList(),0);
    }

    public static <T> ListResult<T> of(List<T> list, long totalCount) {
        return new ListResult<>(list, totalCount);
    }

    public static <T> ListResult<T> of(List<T> list) {
        ListResult<T> result = new ListResult<>();
        result.setList(list);
        return result;
    }
}
