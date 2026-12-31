package com.backend.user.model;

import lombok.Data;

/** 用户修改密码请求体。 */
@Data
public class UserChangePasswordRequest {
    private String oldPassword;
    private String newPassword;
}
