package com.backend.admin.model;

import lombok.Getter;

/**
 * 后台管理业务异常：携带 ApiResponse 语义错误码（400/401/404/429/502 等）。
 * 由 AdminExceptionHandler 统一转为 {code, data:{message}}，HTTP 状态保持 200。
 */
@Getter
public class AdminApiException extends RuntimeException {

    private final int code;

    public AdminApiException(int code, String message) {
        super(message);
        this.code = code;
    }
}
