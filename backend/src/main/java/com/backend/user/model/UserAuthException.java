package com.backend.user.model;

/**
 * 用户认证接口的异常（code 沿用项目 {code, data:{message}} 约定）。
 */
public class UserAuthException extends RuntimeException {

    private final int code;

    public UserAuthException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
