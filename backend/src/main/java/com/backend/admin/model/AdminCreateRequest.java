package com.backend.admin.model;

import lombok.Data;

/** 新增管理员请求体。 */
@Data
public class AdminCreateRequest {
    private String username;
    private String password;
}
