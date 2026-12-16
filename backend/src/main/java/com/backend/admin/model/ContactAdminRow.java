package com.backend.admin.model;

import com.backend.document.ContactDocument;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 后台联系人管理列表行（GET /api/admin/contacts）。
 *
 * <p>只暴露列表展示所需的轻量字段；预警信息为 {@code RelationGraphService.warningFor}
 * 的分类结果（无预警时为 null），完整联系人文档与亲密度四分量由详情端点返回。
 */
@Data
@NoArgsConstructor
public class ContactAdminRow {

    private String id;
    private String name;
    private String relationType;
    private String avatar;
    /** 亲密度（沿用 ContactDocument.intimacy 的 0-100 口径，未落库持久化）。 */
    private int intimacy;
    private int lastContactDays;
    /** 预警分类结果：{contactId,type,level,reason,dismissed}；无预警为 null。 */
    private Map<String, Object> warning;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 由联系人文档 + 预警分类结果构建列表行。 */
    public static ContactAdminRow of(ContactDocument doc, Map<String, Object> warning) {
        ContactAdminRow row = new ContactAdminRow();
        row.setId(doc.getId());
        row.setName(doc.getName());
        row.setRelationType(doc.getRelationType());
        row.setAvatar(doc.getAvatar());
        row.setIntimacy(doc.getIntimacy());
        row.setLastContactDays(doc.getLastContactDays());
        row.setWarning(warning);
        row.setCreatedAt(doc.getCreatedAt());
        row.setUpdatedAt(doc.getUpdatedAt());
        return row;
    }
}
