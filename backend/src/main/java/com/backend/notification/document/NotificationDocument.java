package com.backend.notification.document;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * 用户站内消息（集合 {@code user_notification}）。
 *
 * <p>只存系统生成的反馈（周报生成、连续训练里程碑、徽章解锁），不含对话内容或社交关系数据。
 * {@code _id} 为确定性业务键（如 {@code weekly:{userId}:{weekKey}}），写入按 id 幂等去重。
 */
@Document("user_notification")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDocument {

    @Id
    private String id;

    private Long userId;

    /** 消息类型：weekly_report / streak / badge */
    private String type;

    private String title;

    private String content;

    /** 点击跳转的小程序页面路径（可空） */
    private String link;

    private boolean read;

    private LocalDateTime createdAt;
}
