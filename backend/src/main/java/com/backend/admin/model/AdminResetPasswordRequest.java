package com.backend.admin.model;

import lombok.Data;

/** 管理员重置密码请求体。 */
@Data
public class AdminResetPasswordRequest {
    private String newPassword;
}
