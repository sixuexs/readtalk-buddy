package com.backend.controller;

import com.backend.bootstrap.DataInitializer;
import com.backend.client.LlmClient;
import com.backend.model.ApiResponse;
import com.backend.repository.ChatMessageRepository;
import com.backend.repository.ContactRepository;
import com.backend.repository.DemoDocumentRepository;
import com.backend.repository.SimulationSessionRepository;
import com.backend.repository.UserProfileRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

// 演示辅助接口：状态自检 + 一键恢复种子数据
@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final DataInitializer dataInitializer;
    private final LlmClient llmClient;
    private final UserProfileRepository userProfileRepository;
    private final ContactRepository contactRepository;
    private final SimulationSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final DemoDocumentRepository documentRepository;

    public DemoController(DataInitializer dataInitializer,
                          LlmClient llmClient,
                          UserProfileRepository userProfileRepository,
                          ContactRepository contactRepository,
                          SimulationSessionRepository sessionRepository,
                          ChatMessageRepository messageRepository,
                          DemoDocumentRepository documentRepository) {
        this.dataInitializer = dataInitializer;
        this.llmClient = llmClient;
        this.userProfileRepository = userProfileRepository;
        this.contactRepository = contactRepository;
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.documentRepository = documentRepository;
    }

    /** 恢复种子数据：清空会话 / 消息 / 联系人 / 文档后重新灌入 */
    @PostMapping("/reset")
    public ApiResponse<Map<String, Object>> reset() {
        return ApiResponse.ok(dataInitializer.reset());
    }

    /** 演示状态自检：大模型是否可用、当前有多少数据 */
    @GetMapping("/status")
    public ApiResponse<Map<String, Object>> status() {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("llmEnabled", llmClient.isEnabled());
        res.put("llmMode", llmClient.isEnabled() ? llmClient.providerName() : "local");
        res.put("llmDescription", llmClient.modeDescription());
        res.put("model", llmClient.activeModel());
        res.put("userProfiles", userProfileRepository.count());
        res.put("contacts", contactRepository.count());
        res.put("sessions", sessionRepository.count());
        res.put("messages", messageRepository.count());
        res.put("documents", documentRepository.count());
        res.put("serverTime", System.currentTimeMillis());
        return ApiResponse.ok(res);
    }
}
