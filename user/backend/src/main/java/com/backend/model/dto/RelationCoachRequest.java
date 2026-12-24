package com.backend.model.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

// 关系维护顾问请求：联系人档案来自前端图谱（当前图谱用的是本地联系人数据）
@Data
public class RelationCoachRequest {

    private String id;
    private String name;
    private String relationType;
    /** 亲密度 0–100 */
    private Integer intimacy;
    private String personality;
    private List<String> interests = new ArrayList<>();
    private List<String> labels = new ArrayList<>();
    /** 距上次联系的天数 */
    private Integer lastContactDays;
    /** 备注 / 共同经历 */
    private String note;

    /** 追问内容（仅 /ask 使用） */
    private String question;
    /** 多轮上下文（仅 /ask 使用） */
    private List<Turn> history = new ArrayList<>();

    @Data
    public static class Turn {
        /** user / assistant */
        private String role;
        private String content;
    }
}
