package com.rag.exception;

import com.rag.dto.ErrorCodeI;


/**
 * 业务异常，用于表示业务逻辑中的可预期错误
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public class BusinessException extends BaseException {

    private static final long serialVersionUID = 1L;

    private String errCode;
    private String errMessage;

    public BusinessException(ErrorCodeI errorCodeI) {
        this(errorCodeI.getErrCode(), errorCodeI.getErrMessage());
    }

    public BusinessException() {
    }


    public BusinessException(String errMessage) {
        this("500", errMessage);
    }

    public BusinessException(String errCode, String errMessage) {
        this(errCode, errMessage, null);
    }

    public BusinessException(String errCode, Throwable cause) {
        this(errCode, null, cause);
    }

    public BusinessException(String errCode, String errMessage, Throwable cause) {
        super(errMessage, cause);
        this.errCode = errCode;
        this.errMessage = errMessage;
    }

    public String getErrCode() {
        return this.errCode;
    }

    public void setErrCode(String errCode) {
        this.errCode = errCode;
    }

    public String getErrMessage() {
        return this.errMessage;
    }

    public void setErrMessage(String errMessage) {
        this.errMessage = errMessage;
    }

}