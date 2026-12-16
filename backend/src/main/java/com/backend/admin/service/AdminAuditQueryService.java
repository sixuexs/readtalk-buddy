package com.backend.admin.service;

import com.backend.admin.document.AdminAuditLogDocument;
import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.PageResult;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 审计日志只读查询服务。
 *
 * <p>用 MongoTemplate 直查：先 count 取总数，再 skip/limit 取当页数据，按 createdAt 倒序。
 * 过滤条件均为可选：username / action 精确匹配，from / to 为 ISO 本地日期时间区间
 * （createdAt &gt;= from、createdAt &lt;= to）。分页参数在服务层统一钳制。
 */
@Service
public class AdminAuditQueryService {

    /** 默认单页条数。 */
    public static final int DEFAULT_PAGE_SIZE = 20;

    /** 单页最大条数（防止一次拉取过多数据）。 */
    public static final int MAX_PAGE_SIZE = 200;

    private final MongoTemplate mongoTemplate;

    public AdminAuditQueryService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * 分页查询审计日志。
     *
     * @param page     页码，从 1 起（小于 1 按 1 处理）
     * @param size     单页条数（钳制到 1..200；接口层未传时默认 20）
     * @param username 可选，按操作管理员精确过滤
     * @param action   可选，按动作精确过滤
     * @param from     可选，ISO 本地日期时间字符串，createdAt &gt;= from
     * @param to       可选，ISO 本地日期时间字符串，createdAt &lt;= to
     */
    public PageResult<AdminAuditLogDocument> query(int page, int size,
                                                   String username, String action,
                                                   String from, String to) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));

        Query query = buildQuery(username, action, from, to);
        long total = mongoTemplate.count(query, AdminAuditLogDocument.class);

        query.skip((long) (safePage - 1) * safeSize)
                .limit(safeSize)
                .with(Sort.by(Sort.Direction.DESC, "createdAt"));
        List<AdminAuditLogDocument> list = mongoTemplate.find(query, AdminAuditLogDocument.class);

        return PageResult.of(list, total, safePage, safeSize);
    }

    /** 组装查询条件：可选字段为空则忽略。 */
    private Query buildQuery(String username, String action, String from, String to) {
        Query query = new Query();
        if (hasText(username)) {
            query.addCriteria(Criteria.where("username").is(username.trim()));
        }
        if (hasText(action)) {
            query.addCriteria(Criteria.where("action").is(action.trim()));
        }

        LocalDateTime fromTime = parseTime(from);
        LocalDateTime toTime = parseTime(to);
        if (fromTime != null || toTime != null) {
            Criteria createdAt = Criteria.where("createdAt");
            if (fromTime != null) {
                createdAt = createdAt.gte(fromTime);
            }
            if (toTime != null) {
                createdAt = createdAt.lte(toTime);
            }
            query.addCriteria(createdAt);
        }
        return query;
    }

    /** 解析 ISO 本地日期时间；为空返回 null，格式非法抛 400。 */
    private LocalDateTime parseTime(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new AdminApiException(400, "时间格式不正确");
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
