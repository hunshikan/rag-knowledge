package com.rag.exception;

import com.rag.dto.ErrorCodeI;

/**
 * 基础错误码枚举，定义系统通用的错误码常量
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public enum BasicErrorCode implements ErrorCodeI {

    /**
     * 成功
     */
    SUCCESS("200", "ok"),

    /**
     * 系统错误
     */
    ERROR("500", "system.error"),

    /**
     * 参数异常
     */
    PARAMS_ERROR("400", "params.illegal"),

    /**
     * 超时
     */
    TIMEOUT("504", "timeout"),

    SOCKET_TIMEOUT("502", "timeout.socket"),

    /**
     * 并发冲突（数据已过期）
     */
    CONCURRENCY_CONFLICT("600", "concurrency.conflict"),

    ;

    private String errCode;
    private String errMsg;

    BasicErrorCode(String errCode, String errMsg) {
        this.errCode = errCode;
        this.errMsg = errMsg;
    }

    @Override
    public String getErrCode() {
        return errCode;
    }

    @Override
    public String getErrMessage() {
        return errMsg;
    }
}
