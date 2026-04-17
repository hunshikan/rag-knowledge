package com.rag.exception;

import com.rag.dto.ErrorCodeI;

/**
 * 异常基类，所有自定义运行时异常的公共父类
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public abstract class BaseException extends RuntimeException {

    private static final long serialVersionUID = 1L;


    public BaseException() {
    }

    public BaseException(String errMessage) {
        super(errMessage);
    }

    public BaseException(ErrorCodeI errorCodeI) {
        super(errorCodeI.getErrMessage());
    }

    public BaseException(String errMessage, Throwable e) {
        super(errMessage, e);
    }

}
