package com.backend;

import com.backend.service.ScoringService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 全链路接口测试：本地模板模式（不依赖网络与密钥）
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
        "llm.provider=local",
        "llm.siliconflow.api-key=",
        "llm.modelscope.api-key="
})
class SimulationApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ScoringService scoringService;

    @Test
    @Order(1)
    void configReturnsThemesAndPersonalities() throws Exception {
        mvc.perform(get("/api/simulation/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.themes.length()").value(5))
                .andExpect(jsonPath("$.data.personalities.length()").value(4));
    }

    @Test
    @Order(2)
    void startAndSendTriggersAutoScoring() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "theme", "读书交流",
                "personality", "不善交际慢热"));

        MvcResult start = mvc.perform(post("/api/simulation/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.sessionId").isNotEmpty())
                .andExpect(jsonPath("$.data.greeting.content").isNotEmpty())
                .andReturn();

        String sessionId = objectMapper.readTree(start.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("sessionId").asText();
        assertThat(sessionId).startsWith("sim-");

        String[] texts = {
                "我最近在读《人类简史》，读到农业革命那一章，有点被说服了。",
                "我觉得他说“农业革命是最大的骗局”挺冲击的，因为个体反而更累了，比如每天重复劳作。",
                "你是说我们都在为文明付代价，对吗？你呢，你读的时候是什么感受？"
        };

        for (int i = 0; i < texts.length; i++) {
            Map<String, Object> send = new LinkedHashMap<>();
            send.put("scenarioId", sessionId);
            send.put("message", texts[i]);
            MvcResult result = mvc.perform(post("/api/simulation/send")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(send)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.reply.content").isNotEmpty())
                    .andReturn();
            Map<?, ?> payload = objectMapper.readValue(
                    result.getResponse().getContentAsString(StandardCharsets.UTF_8), Map.class);
            Map<?, ?> data = (Map<?, ?>) payload.get("data");
            if (i < texts.length - 1) {
                assertThat(data.get("scored")).isEqualTo(false);
            } else {
                // 第 3 条用户发言触发自动评分
                assertThat(data.get("scored")).isEqualTo(true);
                Map<?, ?> scoreResult = (Map<?, ?>) data.get("scoreResult");
                assertThat(scoreResult).isNotNull();
                int score = ((Number) scoreResult.get("score")).intValue();
                assertThat(score).isBetween(40, 96);
                Map<?, ?> subScores = (Map<?, ?>) scoreResult.get("subScores");
                assertThat(subScores).hasSize(16);
                Map<?, ?> dims = (Map<?, ?>) scoreResult.get("dimensions");
                assertThat(dims.keySet().stream().map(String::valueOf).toList())
                        .contains("clarity", "logicality", "empathyListening", "interactivity", "relaxation");
            }
        }

        // 历史 + 摘要列表
        mvc.perform(get("/api/simulation/history").param("sessionId", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.messages.length()").value(7))
                .andExpect(jsonPath("$.data.scored").value(true));

        mvc.perform(get("/api/simulation/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].sessionId").isNotEmpty())
                .andExpect(jsonPath("$.data[0].messageCount").isNumber());
    }

    @Test
    @Order(3)
    void profileAndPlanExposeAggregatedData() throws Exception {
        mvc.perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalSessions").value(org.hamcrest.Matchers.greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.data.avgClarity").isNumber())
                .andExpect(jsonPath("$.data.badges").isArray())
                .andExpect(jsonPath("$.data.scoreHistory").isArray());

        mvc.perform(get("/api/plan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.insufficientData").value(false))
                .andExpect(jsonPath("$.data.plan.tasks.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.recommendation.subSkill").isNotEmpty());

        mvc.perform(get("/api/plan/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.items").isArray());

        mvc.perform(get("/api/profile/subskills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(16));
    }

    @Test
    @Order(4)
    void contactsAndCharacters() throws Exception {
        mvc.perform(get("/api/contacts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(7))
                .andExpect(jsonPath("$.data.items[0].personality").isNotEmpty());

        mvc.perform(get("/api/contacts/p1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.suggestedTopics").isArray())
                .andExpect(jsonPath("$.data.suggestedOpener").isNotEmpty());

        mvc.perform(get("/api/contacts/characters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3));
    }

    @Test
    @Order(5)
    void demoResetRestoresSeedData() throws Exception {
        mvc.perform(post("/api/demo/reset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.sessions").value(3))
                .andExpect(jsonPath("$.data.contacts").value(7));

        mvc.perform(get("/api/simulation/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3));

        mvc.perform(get("/api/demo/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.llmMode").value("local"))
                .andExpect(jsonPath("$.data.sessions").value(3));
    }

    @Test
    @Order(6)
    void scoringFavorsRicherAnswers() {
        List<String> strong = List.of(
                "我的看法是这书值得读，因为作者把失败写得很具体，比如第三章那段。",
                "你是说你也读到那段了，对吗？我最喜欢的是结尾，读到这里我有点难受。",
                "说到这个，我最近还在看同一位作者的另一本，你呢？你平时读他的书吗？");
        List<String> weak = List.of(
                "嗯，那个，我平时不太看书，就是随便翻翻。",
                "可能就是，那个，小说吧，也说不太清楚。",
                "不好意思，我不太会说这些。");

        ScoringService.Result strongResult = scoringService.evaluate(strong, "读书交流");
        ScoringService.Result weakResult = scoringService.evaluate(weak, "书友初识");
        assertThat(strongResult.score()).isGreaterThan(weakResult.score());
        assertThat(strongResult.score() - weakResult.score()).isGreaterThanOrEqualTo(8);
        assertThat(strongResult.subScores().get("filler_control"))
                .isGreaterThan(weakResult.subScores().get("filler_control"));
    }
}
