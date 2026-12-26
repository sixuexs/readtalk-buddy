package com.backend.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// 单条对话消息（与前端 types/simulation.ts 的 Message 字段一致）
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageDto {

    private String id;

    // self 用户 / other 模拟对方
    private String role;

    private String avatar;

    private String content;

    // 毫秒时间戳，前端直接 new Date(timestamp)
    private Long timestamp;
}
