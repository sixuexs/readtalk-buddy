package com.backend.user.web;

import com.backend.document.UserProfileDocument;
import com.backend.repository.UserProfileRepository;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 用户认证 Web 集成测试：拦截器放行/拦截、注册登录、登出失效、数据隔离（新用户看不到演示用户会话）。
 * 使用本地 Mongo 真实读写；测试账号结束即清理。
 */
@SpringBootTest
@AutoConfigureMockMvc
class UserAuthWebTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private UserAccountRepository userRepo;
    @Autowired
    private UserProfileRepository profileRepo;

    private JsonNode body(String json) throws Exception {
        return mapper.readTree(json);
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/user/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void demoLoginAndAuthenticatedRequestsWork() throws Exception {
        String loginJson = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"demo\",\"password\":\"demo123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        String token = body(loginJson).path("data").path("token").asText();
        assertFalse(token.isBlank());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("demo"));

        mockMvc.perform(get("/api/user/profile").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(0));

        // 演示用户应能看到历史会话
        String sessionsJson = mockMvc.perform(get("/api/simulation/sessions")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        assertTrue(body(sessionsJson).path("data").isArray());
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"demo\",\"password\":\"not-the-password\"}"))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void registerIsolatesNewUserAndLogoutInvalidatesToken() throws Exception {
        String username = "t_" + (System.nanoTime() % 100000000L);
        Long userId = null;
        try {
            String regJson = mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"" + username + "\",\"password\":\"secret1\",\"nickname\":\"测试用户\"}"))
                    .andExpect(jsonPath("$.code").value(0))
                    .andReturn().getResponse().getContentAsString();
            JsonNode data = body(regJson).path("data");
            String token = data.path("token").asText();
            userId = data.path("user").path("id").asLong();
            assertTrue(userId > 1, "新用户 ID 应排在演示用户之后");

            // 新用户会话列表为空（与演示用户数据隔离）
            mockMvc.perform(get("/api/simulation/sessions").header("Authorization", "Bearer " + token))
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.length()").value(0));

            // 新用户看不到演示用户的画像内容
            mockMvc.perform(get("/api/user/profile").header("Authorization", "Bearer " + token))
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.userId").value(userId))
                    .andExpect(jsonPath("$.data.displayName").value("测试用户"));

            // 新用户不能访问演示用户的联系人与计划
            mockMvc.perform(get("/api/relation/graph").header("Authorization", "Bearer " + token))
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.contacts.length()").value(0));
            mockMvc.perform(get("/api/plan/current").header("Authorization", "Bearer " + token))
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.plan").doesNotExist());

            // 登出后旧 token 立即失效
            mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token))
                    .andExpect(jsonPath("$.code").value(0));
            mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                    .andExpect(jsonPath("$.code").value(401));
        } finally {
            if (userId != null) {
                for (UserProfileDocument p : profileRepo.findAll()) {
                    if (userId.equals(p.getUserId())) {
                        profileRepo.deleteById(p.getId());
                    }
                }
                userRepo.deleteById(userId);
            }
        }
    }
}
