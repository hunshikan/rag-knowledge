package com.rag.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

/**
 * 统一响应结果封装，继承Response并携带泛型数据体
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Setter
@Getter
public class Result<T> extends Response {

    @Serial
    private static final long serialVersionUID = 1L;

    private T data;

    public static <T> Result<T> ok() {
        return new Result<T>();
    }

    public static <T> Result<T> ok(T data) {
        Result<T> response = new Result<>();
        response.setData(data);
        return response;
    }

    public static <T> Result<T> fail(String message) {
        return buildFail(null, "500", message);
    }

    public static <T> Result<T> fail(String code, String message) {
        return buildFail(null, code, message);
    }

    public static <T> Result<T> fail(ErrorCodeI resultCode) {
        return buildFail(null, resultCode.getErrCode(), resultCode.getErrMessage());
    }

    public static <T> Result<T> failOfData(T data, String code, String message) {
        return buildFail(data, code, message);
    }

    private static <T> Result<T> buildFail(T data, String code, String message) {
        Result<T> resultData = new Result<>();
        resultData.setSuccess(false);
        resultData.setData(data);
        resultData.setCode(code);
        resultData.setMessage(message);
        return resultData;
    }

    @Override
    public String toString() {
        return "Response{code=" + this.getCode() + "', message='" + this.getMessage() + "', data='" + this.data + "'" + '}';
    }

}
