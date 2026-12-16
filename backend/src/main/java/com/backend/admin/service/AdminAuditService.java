package com.backend.admin.service;

import com.backend.admin.document.AdminAuditLogDocument;
import com.backend.admin.repository.AdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 审计写入收口。审计失败只记日志，绝不阻断业务操作。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminAuditService {

    private final AdminAuditLogRepository repo;

    public void record(String username, String action, String targetType, String targetId,
                       String detail, String ip) {
        try {
            AdminAuditLogDocument doc = new AdminAuditLogDocument();
            doc.setUsername(username);
            doc.setAction(action);
            doc.setTargetType(targetType);
            doc.setTargetId(targetId);
            doc.setDetail(detail);
            doc.setIp(ip);
            doc.setCreatedAt(LocalDateTime.now());
            repo.save(doc);
        } catch (Exception e) {
            log.warn("审计写入失败 action={} target={}: {}", action, targetId, e.getMessage());
        }
    }
}
