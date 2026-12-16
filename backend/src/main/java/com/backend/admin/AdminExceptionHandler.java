package com.backend.admin;

import com.backend.admin.model.AdminApiException;
import com.backend.model.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;
import java.util.NoSuchElementException;

/**
 * 后台管理统一异常映射（仅作用于 com.backend.admin 下的控制器）。
 * 约定：HTTP 200 + ApiResponse{code, data:{message}}，与现有 score 502 写法一致。
 */
@RestControllerAdvice(basePackages = "com.backend.admin")
@Slf4j
public class AdminExceptionHandler {

    @ExceptionHandler(AdminApiException.class)
    public ApiResponse<?> adminApi(AdminApiException e) {
        return new ApiResponse<>(e.getCode(), Map.of("message", e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ApiResponse<?> badRequest(IllegalArgumentException e) {
        return new ApiResponse<>(400, Map.of("message", String.valueOf(e.getMessage())));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ApiResponse<?> notFound(NoSuchElementException e) {
        return new ApiResponse<>(404, Map.of("message", String.valueOf(e.getMessage())));
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<?> internal(Exception e) {
        log.error("admin 接口异常", e);
        return new ApiResponse<>(500, Map.of("message", "服务异常：" + e.getMessage()));
    }
}
