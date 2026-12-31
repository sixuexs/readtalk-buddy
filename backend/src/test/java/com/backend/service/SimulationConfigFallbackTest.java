package com.backend.service;

import com.backend.analytics.service.UserEventService;
import com.backend.constant.SimulationDefaults;
import com.backend.document.SimulationConfigDocument;
import com.backend.model.SimulationConfig;
import com.backend.repository.ContactRepository;
import com.backend.repository.ConversationRepository;
import com.backend.repository.SimulationConfigRepository;
import com.backend.store.ConversationStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * getConfig 可配置化契约测试（P3）：
 * 返回类型仍为 SimulationConfig{themes:List<String>, personalities:List<String>}；
 * 配置缺失/异常/全禁用回退默认；启用项按 sort 排序。
 */
class SimulationConfigFallbackTest {

    private SimulationConfigRepository configRepo;
    private SimulationService service;

    @BeforeEach
    void setUp() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        configRepo = mock(SimulationConfigRepository.class);
        service = new SimulationService(builder,
                mock(ConversationStore.class),
                mock(ApplicationEventPublisher.class),
                mock(ContactRepository.class),
                mock(ConversationRepository.class),
                mock(IntimacyService.class),
                configRepo,
                mock(UserEventService.class));
    }

    private SimulationConfigDocument doc(List<SimulationConfigDocument.ConfigItem> themes,
                                         List<SimulationConfigDocument.ConfigItem> personalities) {
        SimulationConfigDocument d = new SimulationConfigDocument();
        d.setThemes(themes);
        d.setPersonalities(personalities);
        d.setUpdatedAt(LocalDateTime.now());
        return d;
    }

    @Test
    void missingDocumentFallsBackToDefaults() {
        when(configRepo.findById(anyString())).thenReturn(Optional.empty());
        SimulationConfig config = service.getConfig();
        assertEquals(SimulationDefaults.THEMES, config.getThemes());
        assertEquals(SimulationDefaults.PERSONALITIES, config.getPersonalities());
    }

    @Test
    void repositoryFailureFallsBackToDefaults() {
        when(configRepo.findById(anyString())).thenThrow(new RuntimeException("mongo down"));
        SimulationConfig config = service.getConfig();
        assertEquals(SimulationDefaults.THEMES, config.getThemes());
        assertEquals(SimulationDefaults.PERSONALITIES, config.getPersonalities());
    }

    @Test
    void enabledItemsSortedBySort() {
        when(configRepo.findById(anyString())).thenReturn(Optional.of(doc(
                List.of(new SimulationConfigDocument.ConfigItem("茶歇闲聊", true, 1),
                        new SimulationConfigDocument.ConfigItem("书友初识", true, 0),
                        new SimulationConfigDocument.ConfigItem("已禁用主题", false, 2)),
                List.of(new SimulationConfigDocument.ConfigItem("幽默风趣社牛", true, 0)))));
        SimulationConfig config = service.getConfig();
        assertEquals(List.of("书友初识", "茶歇闲聊"), config.getThemes());
        assertEquals(List.of("幽默风趣社牛"), config.getPersonalities());
    }

    @Test
    void allDisabledFallsBackPerList() {
        when(configRepo.findById(anyString())).thenReturn(Optional.of(doc(
                List.of(new SimulationConfigDocument.ConfigItem("全禁用", false, 0)),
                List.of(new SimulationConfigDocument.ConfigItem("乐观开朗自来熟", true, 0)))));
        SimulationConfig config = service.getConfig();
        // 主题全禁用 → 回退默认；性格有启用项 → 用配置
        assertEquals(SimulationDefaults.THEMES, config.getThemes());
        assertEquals(List.of("乐观开朗自来熟"), config.getPersonalities());
    }

    @Test
    void blankNamesFiltered() {
        when(configRepo.findById(anyString())).thenReturn(Optional.of(doc(
                List.of(new SimulationConfigDocument.ConfigItem("  ", true, 0),
                        new SimulationConfigDocument.ConfigItem("有效主题", true, 1)),
                SimulationDefaults.PERSONALITIES.stream()
                        .map(n -> new SimulationConfigDocument.ConfigItem(n, true, 0)).toList())));
        SimulationConfig config = service.getConfig();
        assertEquals(List.of("有效主题"), config.getThemes());
    }
}
