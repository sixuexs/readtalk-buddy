package com.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 关系维护顾问接口：本地模板模式，验证无 Key 时也能给出建议与追问回答
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "llm.provider=local",
        "llm.siliconflow.api-key=",
        "llm.modelscope.api-key="
})
class RelationCoachApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Map<String, Object> contactBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", "p7");
        body.put("name", "郑十一");
        body.put("relationType", "朋友");
        body.put("intimacy", 38);
        body.put("personality", "随和健谈");
        body.put("interests", List.of("徒步", "摄影"));
        body.put("labels", List.of("泛社交"));
        body.put("lastContactDays", 52);
        body.put("note", "上学期社团活动认识");
        return body;
    }

    @Test
    void adviceFallsBackToLocalRules() throws Exception {
        mvc.perform(post("/api/coach/relation/advice")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contactBody())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.contactName").value("郑十一"))
                .andExpect(jsonPath("$.data.degraded").value(true))
                .andExpect(jsonPath("$.data.advice.length()").value(3))
                .andExpect(jsonPath("$.data.advice[0].content").isNotEmpty())
                .andExpect(jsonPath("$.data.opener").isNotEmpty());
    }

    @Test
    void askReturnsLocalReplyWithHistory() throws Exception {
        Map<String, Object> body = contactBody();
        body.put("question", "第一句能再短点吗？");
        body.put("history", List.of(
                Map.of("role", "user", "content", "怎么开口比较好？"),
                Map.of("role", "assistant", "content", "先分享一张徒步照片。")));
        mvc.perform(post("/api/coach/relation/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.degraded").value(true))
                .andExpect(jsonPath("$.data.reply").isNotEmpty());
    }

    @Test
    void askWithoutQuestionIsRejected() throws Exception {
        mvc.perform(post("/api/coach/relation/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contactBody())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }
}
