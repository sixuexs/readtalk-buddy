package com.backend.model;

// 业务异常：由 GlobalExceptionHandler 统一转成 ApiResponse.fail(code, message)
public class ApiException extends RuntimeException {
    private final int code;

    public ApiException(int code, String message) {
        super(message);
        this.code = code;
    }

    public ApiException(String message) {
        this(400, message);
    }

    public int getCode() {
        return code;
    }
}
