package com.rag.dto;

/**
 * 错误码接口，定义统一的错误码和错误信息规范
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public interface ErrorCodeI {
    String getErrCode();

    String getErrMessage();
}
