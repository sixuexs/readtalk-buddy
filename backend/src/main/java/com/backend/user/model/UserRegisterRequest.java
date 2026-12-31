package com.backend.user.model;

import lombok.Data;

/** 用户注册请求体。 */
@Data
public class UserRegisterRequest {
    private String username;
    private String password;
    private String nickname;
}
