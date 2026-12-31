package com.backend.user;

import com.backend.model.ApiResponse;
import com.backend.user.model.UserAuthException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * 用户端认证异常映射：HTTP 200 + {code, data:{message}}。
 */
@RestControllerAdvice(basePackages = "com.backend.user")
@Slf4j
public class UserExceptionHandler {

    @ExceptionHandler(UserAuthException.class)
    public ApiResponse<?> handleAuth(UserAuthException e) {
        return new ApiResponse<>(e.getCode(), Map.of("message", e.getMessage()));
    }
}
