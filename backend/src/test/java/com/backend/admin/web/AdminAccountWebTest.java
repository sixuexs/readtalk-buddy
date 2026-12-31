package com.backend.admin.web;

import com.backend.admin.document.AdminAuditLogDocument;
import com.backend.admin.document.AdminUserDocument;
import com.backend.admin.repository.AdminAuditLogRepository;
import com.backend.admin.repository.AdminUserRepository;
import com.backend.admin.security.AdminTokenService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理员管理与 token 吊销 Web 集成测试（本地 Mongo 真实读写，结束清理）。
 *
 * <p>不依赖默认 admin 口令：直接写入一个测试操作员账号并签发 token 作为操作人。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminAccountWebTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private AdminUserRepository adminRepo;
    @Autowired
    private AdminAuditLogRepository auditRepo;
    @Autowired
    private AdminTokenService tokenService;

    private final List<String> createdAdminIds = new ArrayList<>();
    private String opUsername;
    private String opId;
    private String opToken;

    @BeforeEach
    void setUpOperator() {
        String suffix = String.valueOf(System.nanoTime() % 100000000L);
        opUsername = "top_" + suffix;
        AdminUserDocument op = new AdminUserDocument();
        op.setUsername(opUsername);
        op.setPasswordHash(new BCryptPasswordEncoder().encode("op-pass-123"));
        op.setRole("admin");
        op.setEnabled(true);
        op.setTokenVersion(0);
        op.setCreatedAt(LocalDateTime.now());
        op.setUpdatedAt(LocalDateTime.now());
        adminRepo.save(op);
        opId = op.getId();
        createdAdminIds.add(opId);
        opToken = tokenService.issueWithVersion(opUsername, 0).token();
    }

    @AfterEach
    void cleanup() {
        for (String id : createdAdminIds) {
            adminRepo.deleteById(id);
        }
        List<AdminAuditLogDocument> noise = auditRepo.findAll().stream()
                .filter(l -> (l.getUsername() != null && l.getUsername().startsWith("top_"))
                        || (l.getTargetId() != null && l.getTargetId().startsWith("tadm_")))
                .toList();
        auditRepo.deleteAll(noise);
        createdAdminIds.clear();
    }

    private JsonNode body(String json) throws Exception {
        return mapper.readTree(json);
    }

    private JsonNode postJson(String url, String token, String payload) throws Exception {
        String res = mockMvc.perform(post(url)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return body(res);
    }

    private JsonNode login(String username, String password) throws Exception {
        String res = mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return body(res);
    }

    @Test
    void createLogoutResetDisableLifecycle() throws Exception {
        String targetUser = "tadm_" + opUsername.substring(4);
        String targetPass = "temp-pass-123";

        // 新增管理员
        JsonNode created = postJson("/api/admin/admins", opToken,
                mapper.writeValueAsString(Map.of("username", targetUser, "password", targetPass)));
        assertEquals(0, created.path("code").asInt());
        String targetId = created.path("data").path("id").asText();
        createdAdminIds.add(targetId);
        assertFalse(created.path("data").path("self").asBoolean());
        assertTrue(created.path("data").path("enabled").asBoolean());

        // 列表：操作员 self=true，新账号 self=false
        String listJson = mockMvc.perform(get("/api/admin/admins").header("Authorization", "Bearer " + opToken))
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        JsonNode items = body(listJson).path("data").path("items");
        boolean opSelf = false;
        boolean targetSelf = true;
        boolean targetFound = false;
        for (JsonNode it : items) {
            if (opUsername.equals(it.path("username").asText())) {
                opSelf = it.path("self").asBoolean();
            }
            if (targetUser.equals(it.path("username").asText())) {
                targetFound = true;
                targetSelf = it.path("self").asBoolean();
            }
        }
        assertTrue(opSelf);
        assertTrue(targetFound);
        assertFalse(targetSelf);

        // 新管理员登录 → me 正常
        JsonNode firstLogin = login(targetUser, targetPass);
        assertEquals(0, firstLogin.path("code").asInt());
        String token1 = firstLogin.path("data").path("token").asText();
        mockMvc.perform(get("/api/admin/auth/me").header("Authorization", "Bearer " + token1))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value(targetUser));

        // 登出 → 旧 token 立即失效，重新登录可再用
        JsonNode out = postJson("/api/admin/auth/logout", token1, "{}");
        assertEquals(0, out.path("code").asInt());
        mockMvc.perform(get("/api/admin/auth/me").header("Authorization", "Bearer " + token1))
                .andExpect(jsonPath("$.code").value(401));
        String token2 = login(targetUser, targetPass).path("data").path("token").asText();
        mockMvc.perform(get("/api/admin/auth/me").header("Authorization", "Bearer " + token2))
                .andExpect(jsonPath("$.code").value(0));

        // 重置密码 → 旧 token 与旧密码立即失效，新密码可登录
        String newPass = "reset-pass-456";
        JsonNode reset = postJson("/api/admin/admins/" + targetId + "/reset-password", opToken,
                mapper.writeValueAsString(Map.of("newPassword", newPass)));
        assertEquals(0, reset.path("code").asInt());
        mockMvc.perform(get("/api/admin/auth/me").header("Authorization", "Bearer " + token2))
                .andExpect(jsonPath("$.code").value(401));
        assertEquals(401, login(targetUser, targetPass).path("code").asInt());
        JsonNode thirdLogin = login(targetUser, newPass);
        assertEquals(0, thirdLogin.path("code").asInt());
        String token3 = thirdLogin.path("data").path("token").asText();

        // 停用 → token 失效且无法登录
        JsonNode disabled = postJson("/api/admin/admins/" + targetId + "/disable", opToken, "{}");
        assertEquals(0, disabled.path("code").asInt());
        assertFalse(disabled.path("data").path("enabled").asBoolean());
        mockMvc.perform(get("/api/admin/auth/me").header("Authorization", "Bearer " + token3))
                .andExpect(jsonPath("$.code").value(401));
        assertEquals(403, login(targetUser, newPass).path("code").asInt());

        // 启用后可重新登录
        JsonNode enabled = postJson("/api/admin/admins/" + targetId + "/enable", opToken, "{}");
        assertEquals(0, enabled.path("code").asInt());
        assertEquals(0, login(targetUser, newPass).path("code").asInt());

        // 守卫：不能停用自己，也不能用该入口重置自己密码
        assertEquals(400, postJson("/api/admin/admins/" + opId + "/disable", opToken, "{}").path("code").asInt());
        assertEquals(400, postJson("/api/admin/admins/" + opId + "/reset-password", opToken,
                mapper.writeValueAsString(Map.of("newPassword", "whatever-123"))).path("code").asInt());
    }

    @Test
    void createValidationAndUnknownId() throws Exception {
        assertEquals(400, postJson("/api/admin/admins", opToken,
                mapper.writeValueAsString(Map.of("username", "ab", "password", "temp-pass-123"))).path("code").asInt());
        assertEquals(400, postJson("/api/admin/admins", opToken,
                mapper.writeValueAsString(Map.of("username", "tadm_short", "password", "short"))).path("code").asInt());
        assertEquals(409, postJson("/api/admin/admins", opToken,
                mapper.writeValueAsString(Map.of("username", opUsername, "password", "temp-pass-123"))).path("code").asInt());

        assertEquals(404, postJson("/api/admin/admins/no-such-id/disable", opToken, "{}").path("code").asInt());
    }
}
