package com.backend.admin.model;

import com.backend.document.ConversationDocument;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 后台会话管理列表行（GET /api/admin/conversations）。
 *
 * <p>详情端点 {@code GET /api/admin/conversations/{id}} 复用本文件的嵌套类
 * {@link Detail}：继承 ConversationDocument 全字段（扁平 JSON），额外附
 * {@code relatedContactName}，前端可与小程序会话详情共用渲染逻辑。
 */
@Data
@NoArgsConstructor
public class ConversationAdminSummary {

    private String id;
    private String theme;
    private String personality;
    /** 规范化后的来源：null/空白 → simulation。 */
    private String origin;
    /** null = 未评分。 */
    private Integer score;
    private int messageCount;
    private String relatedContactId;
    /** 关联书友姓名；未关联或书友已删时为 null。 */
    private String relatedContactName;
    private String focusSubSkill;
    private LocalDateTime createdAt;
    /** 末条消息时间戳（毫秒），无消息为 0。 */
    private long lastActivity;

    /**
     * 会话详情：ConversationDocument 全字段 + relatedContactName（扁平结构）。
     *
     * <p>继承仅用于复用字段与 getter，不参与 MongoDB 持久化（无 @Document 注解）。
     */
    @Data
    @NoArgsConstructor
    @EqualsAndHashCode(callSuper = true)
    public static class Detail extends ConversationDocument {

        /** 关联书友姓名；未关联时为 null。 */
        private String relatedContactName;

        /** 由会话文档 + 书友姓名构建详情（逐字段复制，避免共享可变引用之外的副作用）。 */
        public static Detail of(ConversationDocument doc, String relatedContactName) {
            Detail detail = new Detail();
            detail.setId(doc.getId());
            detail.setTheme(doc.getTheme());
            detail.setPersonality(doc.getPersonality());
            detail.setSystemPrompt(doc.getSystemPrompt());
            detail.setScore(doc.getScore());
            detail.setRelatedContactId(doc.getRelatedContactId());
            detail.setUserId(doc.getUserId());
            detail.setOrigin(doc.getOrigin());
            detail.setEvaluation(doc.getEvaluation());
            detail.setSelfState(doc.getSelfState());
            detail.setSelfComment(doc.getSelfComment());
            detail.setFocusSubSkill(doc.getFocusSubSkill());
            detail.setFocusBaseline(doc.getFocusBaseline());
            detail.setPrescriptionTaskId(doc.getPrescriptionTaskId());
            detail.setMessages(doc.getMessages());
            detail.setCreatedAt(doc.getCreatedAt());
            detail.setUpdatedAt(doc.getUpdatedAt());
            detail.setRelatedContactName(relatedContactName);
            return detail;
        }
    }
}
