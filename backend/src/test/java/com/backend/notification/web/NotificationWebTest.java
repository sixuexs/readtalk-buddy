package com.backend.notification.web;

import com.backend.document.UserProfileDocument;
import com.backend.notification.document.NotificationDocument;
import com.backend.notification.repository.NotificationRepository;
import com.backend.notification.service.NotificationService;
import com.backend.repository.UserProfileRepository;
import com.backend.user.repository.UserAccountRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 阶段 2 Web 集成测试：空画像兜底 + 站内消息列表/已读/归属校验（本地 Mongo 真实读写，结束清理）。
 */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationWebTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private NotificationRepository notificationRepo;
    @Autowired
    private UserAccountRepository userRepo;
    @Autowired
    private UserProfileRepository profileRepo;

    private final List<Long> createdUsers = new ArrayList<>();
    private final List<String> createdNotifications = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (String id : createdNotifications) {
            notificationRepo.deleteById(id);
        }
        for (Long userId : createdUsers) {
            for (UserProfileDocument p : profileRepo.findAll()) {
                if (userId.equals(p.getUserId())) {
                    profileRepo.deleteById(p.getId());
                }
            }
            userRepo.deleteById(userId);
        }
        createdNotifications.clear();
        createdUsers.clear();
    }

    private JsonNode body(String json) throws Exception {
        return mapper.readTree(json);
    }

    /** 注册临时用户，返回 [token, userId]。 */
    private Object[] register() throws Exception {
        String username = "tn_" + (System.nanoTime() % 100000000L);
        String json = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret1\",\"nickname\":\"消息测试\"}"))
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        JsonNode data = body(json).path("data");
        long userId = data.path("user").path("id").asLong();
        createdUsers.add(userId);
        return new Object[]{data.path("token").asText(), userId};
    }

    @Test
    void emptyProfileFallbackWhenDocumentMissing() throws Exception {
        Object[] reg = register();
        String token = (String) reg[0];
        long userId = (Long) reg[1];

        // 模拟历史账号/种子账号：账号存在但无画像文档
        for (UserProfileDocument p : profileRepo.findAll()) {
            if (userId == p.getUserId()) {
                profileRepo.deleteById(p.getId());
            }
        }

        mockMvc.perform(get("/api/user/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.userId").value(userId))
                .andExpect(jsonPath("$.data.displayName").value("消息测试"))
                .andExpect(jsonPath("$.data.totalSessions").value(0))
                .andExpect(jsonPath("$.data.overallScore").value(0))
                .andExpect(jsonPath("$.data.streakDays").value(0));

        // 兜底不落库：GET 后仍无文档，保存名片时才建档
        assertTrue(profileRepo.findByUserId(userId).isEmpty());
        mockMvc.perform(put("/api/user/profile")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"biography\":\"你好\"}"))
                .andExpect(jsonPath("$.code").value(0));
        assertTrue(profileRepo.findByUserId(userId).isPresent());
    }

    @Test
    void listUnreadMarkReadAndMarkAll() throws Exception {
        Object[] reg = register();
        String token = (String) reg[0];
        long userId = (Long) reg[1];

        mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.items.length()").value(0))
                .andExpect(jsonPath("$.data.unread").value(0));

        String id1 = "test-notif:" + userId + ":1";
        String id2 = "test-notif:" + userId + ":2";
        createdNotifications.add(id1);
        createdNotifications.add(id2);
        assertTrue(notificationService.notifyOnce(id1, userId, "weekly_report", "上周训练周报已生成", "内容一", "/pages/plan/plan?seg=growth"));
        Thread.sleep(5);
        assertTrue(notificationService.notifyOnce(id2, userId, "streak", "连续训练 3 天", "内容二", "/pages/plan/plan?seg=growth"));
        // 幂等：同 id 重复写入不再新增
        assertFalse(notificationService.notifyOnce(id2, userId, "streak", "重复", "重复", null));

        mockMvc.perform(get("/api/notifications?limit=10").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].id").value(id2))
                .andExpect(jsonPath("$.data.items[0].read").value(false))
                .andExpect(jsonPath("$.data.unread").value(2));

        mockMvc.perform(get("/api/notifications/unread-count").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.unread").value(2));

        mockMvc.perform(post("/api/notifications/" + id1 + "/read").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.unread").value(1));

        mockMvc.perform(post("/api/notifications/read-all").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.updated").value(1))
                .andExpect(jsonPath("$.data.unread").value(0));

        mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.items[0].read").value(true))
                .andExpect(jsonPath("$.data.unread").value(0));
    }

    @Test
    void cannotMarkOthersNotification() throws Exception {
        Object[] reg = register();
        String token = (String) reg[0];
        long userId = (Long) reg[1];

        String foreignId = "test-notif:foreign:" + userId;
        createdNotifications.add(foreignId);
        assertTrue(notificationService.notifyOnce(foreignId, 1L, "streak", "演示用户的消息", "内容", null));

        mockMvc.perform(post("/api/notifications/" + foreignId + "/read").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(404));

        NotificationDocument still = notificationRepo.findById(foreignId).orElseThrow();
        assertFalse(still.isRead(), "他人消息不应被标记已读");
    }
}
