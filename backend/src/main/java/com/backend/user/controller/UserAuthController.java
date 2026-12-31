package com.backend.user.controller;

import com.backend.model.ApiResponse;
import com.backend.user.UserContext;
import com.backend.user.model.UserChangePasswordRequest;
import com.backend.user.model.UserLoginRequest;
import com.backend.user.model.UserRegisterRequest;
import com.backend.user.service.UserAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 用户认证端点：/api/auth/register、/login 放行，其余需 Bearer 用户 token。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class UserAuthController {

    private final UserAuthService service;

    @PostMapping("/register")
    public ApiResponse<?> register(@RequestBody UserRegisterRequest req) {
        return ApiResponse.ok(service.register(req.getUsername(), req.getPassword(), req.getNickname()));
    }

    @PostMapping("/login")
    public ApiResponse<?> login(@RequestBody UserLoginRequest req) {
        return ApiResponse.ok(service.login(req.getUsername(), req.getPassword()));
    }

    @GetMapping("/me")
    public ApiResponse<?> me() {
        return ApiResponse.ok(service.me(UserContext.currentUserId()));
    }

    @PostMapping("/logout")
    public ApiResponse<?> logout() {
        service.logout(UserContext.currentUserId());
        return ApiResponse.ok(Map.of("loggedOut", true));
    }

    @PostMapping("/password")
    public ApiResponse<?> changePassword(@RequestBody UserChangePasswordRequest req) {
        return ApiResponse.ok(service.changePassword(
                UserContext.currentUserId(), req.getOldPassword(), req.getNewPassword()));
    }
}
