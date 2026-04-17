package com.rag.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

/**
 * 通用响应基类，包含成功标志、状态码和消息
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Setter
@Getter
public class Response extends BaseDTO {

    @Serial
    private static final long serialVersionUID = 1L;

    private boolean success = true;

    private String code = "200";

    private String message = "success";

    public static Response buildSuccess() {
        Response response = new Response();
        response.setSuccess(true);
        return response;
    }

    public static Response buildFail(String errCode, String errMessage) {
        Response response = new Response();
        response.setSuccess(false);
        response.setCode(errCode);
        response.setMessage(errMessage);
        return response;
    }

    @Override
    public String toString() {
        return "Response [success=" + success + ", errCode=" + code + ", errMessage=" + message + "]";
    }
}
