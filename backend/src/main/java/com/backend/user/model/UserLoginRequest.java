package com.backend.user.model;

import lombok.Data;

/** 用户登录请求体（与管理员登录 DTO 分属不同包，避免混淆）。 */
@Data
public class UserLoginRequest {
    private String username;
    private String password;
}
