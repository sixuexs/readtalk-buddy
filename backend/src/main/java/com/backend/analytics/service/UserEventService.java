package com.backend.analytics.service;

import com.backend.analytics.document.UserEventDocument;
import com.backend.analytics.repository.UserEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 用户行为事件写入服务。
 *
 * <p>硬约束：事件写入失败绝不阻断主业务（登录/训练/计划/周报/画像），
 * 统一捕获异常并只记录 warn 日志；只落动作元数据，不接收对话内容或关系数据。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserEventService {

    private final UserEventRepository eventRepo;

    /**
     * 记录一条行为事件。
     *
     * @param userId 用户 ID（为空直接忽略）
     * @param event  事件类型，见 {@link com.backend.analytics.UserEventTypes}
     * @param target 可选作用对象（主题名 / weekKey 等）
     */
    public void record(Long userId, String event, String target) {
        if (userId == null || event == null || event.isBlank()) {
            return;
        }
        try {
            UserEventDocument doc = new UserEventDocument();
            doc.setUserId(userId);
            doc.setEvent(event);
            doc.setTarget(target);
            doc.setPlatform("backend");
            doc.setCreatedAt(LocalDateTime.now());
            eventRepo.save(doc);
        } catch (Exception e) {
            log.warn("记录用户事件失败（忽略，不影响主流程）: userId={}, event={}, err={}",
                    userId, event, e.getMessage());
        }
    }
}
