package com.backend.analytics.document;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * 用户行为事件（只存动作元数据）。
 *
 * <p>隐私边界：仅 userId / 事件名 / 可选业务标识（如主题名、weekKey）/ 平台 / 时间，
 * 不存储任何对话文本、评分评语、联系人信息。运营分析只读取聚合结果。
 */
@Document("user_event")
@Data
@NoArgsConstructor
public class UserEventDocument {

    @Id
    private String id;

    @Indexed
    private Long userId;

    /** 见 {@link com.backend.analytics.UserEventTypes}。 */
    @Indexed
    private String event;

    /** 事件作用对象：session_start/session_scored 为主题名，plan_adopt 为 weekKey，其余可为 null。 */
    private String target;

    /** 来源端（当前服务端采集统一记为 backend，预留扩展）。 */
    private String platform;

    @Indexed
    private LocalDateTime createdAt;
}
