package com.backend.admin.document;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * 后台操作审计日志。所有管理写操作与登录行为显式记录。
 */
@Document("admin_audit_log")
@Data
@NoArgsConstructor
public class AdminAuditLogDocument {

    @Id
    private String id;

    private String username;

    /** 动作枚举：login / login_failed / password_change / conversation_delete / conversation_rescore /
     *  contact_dismiss / contact_resume / contact_recalculate / contact_delete /
     *  character_create / character_update / character_delete / sim_config_save */
    private String action;

    /** 对象类型：conversation / contact / virtual_character / simulation_config / admin_user / null */
    private String targetType;

    private String targetId;

    /** 操作摘要（JSON 或短文本） */
    private String detail;

    private String ip;

    private LocalDateTime createdAt;
}
