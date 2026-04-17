package com.rag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 分页查询结果封装，包含分页数据、总条数、总页数和当前页码
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {

    /**
     * 分页数据
     */
    private List<T> list;

    /**
     * 总条数
     */
    private long totalCount;

    /**
     * 总页数
     */
    private long totalPage;

    /**
     * 当前页
     */
    private long currentPage;

}
