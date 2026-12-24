package com.backend;

import com.backend.client.LlmClient;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 模型输出清洗的单元测试：避免说话人前缀、思考段、引号混进对话正文
class LlmClientCleanReplyTest {

    @Test
    void stripsSpeakerPrefix() {
        assertEquals("你好呀，今天想聊哪本书？", LlmClient.cleanReply("老周：你好呀，今天想聊哪本书？"));
        assertEquals("你好呀，今天想聊哪本书？", LlmClient.cleanReply("【老周】你好呀，今天想聊哪本书？"));
    }

    @Test
    void stripsThinkBlockAndQuotes() {
        String raw = "<think>先想一下怎么说</think>“哈哈，这段话真有意思，你怎么看？”";
        String cleaned = LlmClient.cleanReply(raw);
        assertTrue(cleaned.startsWith("哈哈"));
        assertTrue(!cleaned.contains("think"));
        assertTrue(!cleaned.startsWith("“"));
    }

    @Test
    void keepsNormalSentence() {
        String raw = "我也觉得表达挺难的，你读到哪一章最触动你？";
        assertEquals(raw, LlmClient.cleanReply(raw));
    }
}
