package com.backend.admin.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginResult {
    private String token;
    private String username;
    /** token 过期时间（epoch 毫秒） */
    private long expiresAt;
}
