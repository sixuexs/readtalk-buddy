package com.backend.admin.service;

import com.backend.admin.model.AdminApiException;
import com.backend.constant.SimulationDefaults;
import com.backend.document.SimulationConfigDocument;
import com.backend.document.SimulationConfigDocument.ConfigItem;
import com.backend.document.VirtualCharacterDocument;
import com.backend.repository.SimulationConfigRepository;
import com.backend.repository.VirtualCharacterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 后台内容配置服务纯单元测试（Mockito mock 两个仓库 + 审计，不启动 Spring）。
 * 覆盖虚拟人物 CRUD 校验/审计与模拟配置 GET 回退、PUT 校验/规范化。
 */
class AdminContentServiceTest {

    private VirtualCharacterRepository virtualCharacterRepo;
    private SimulationConfigRepository simulationConfigRepo;
    private AdminAuditService auditService;
    private AdminContentService service;

    @BeforeEach
    void setUp() {
        virtualCharacterRepo = mock(VirtualCharacterRepository.class);
        simulationConfigRepo = mock(SimulationConfigRepository.class);
        auditService = mock(AdminAuditService.class);
        service = new AdminContentService(virtualCharacterRepo, simulationConfigRepo, auditService);
    }

    // ──── 虚拟人物：创建校验 ────

    @Test
    void createCharacterRejectsBlankName() {
        VirtualCharacterDocument request = characterRequest("   ", null, null, null);

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.createCharacter(request, "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        assertEquals("人物名不能为空且不超过64字", e.getMessage());
        verifyNoInteractions(virtualCharacterRepo, auditService);
    }

    @Test
    void createCharacterRejectsNullName() {
        VirtualCharacterDocument request = characterRequest(null, null, null, null);

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.createCharacter(request, "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        verifyNoInteractions(virtualCharacterRepo, auditService);
    }

    @Test
    void createCharacterRejectsTooLongName() {
        VirtualCharacterDocument request = characterRequest("名".repeat(65), null, null, null);

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.createCharacter(request, "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        assertEquals("人物名不能为空且不超过64字", e.getMessage());
        verifyNoInteractions(virtualCharacterRepo, auditService);
    }

    @Test
    void createCharacterTrimsNameFillsDefaultsAndAudits() {
        VirtualCharacterDocument request = characterRequest("  新人物  ", "乐观", null, null);
        request.setDescription("简介");
        when(virtualCharacterRepo.save(any(VirtualCharacterDocument.class))).thenAnswer(invocation -> {
            VirtualCharacterDocument doc = invocation.getArgument(0);
            doc.setId("new-id");
            return doc;
        });

        VirtualCharacterDocument result = service.createCharacter(request, "admin", "1.2.3.4");

        assertAll(
                () -> assertEquals("new-id", result.getId()),
                () -> assertEquals("新人物", result.getName()),
                () -> assertEquals("乐观", result.getPersonality()),
                () -> assertEquals("简介", result.getDescription()),
                () -> assertNotNull(result.getInterests()),
                () -> assertTrue(result.getInterests().isEmpty()),
                () -> assertNotNull(result.getLabels()),
                () -> assertTrue(result.getLabels().isEmpty()),
                () -> assertNotNull(result.getCreatedAt()),
                () -> assertNotNull(result.getUpdatedAt()));
        verify(auditService).record("admin", "character_create", "virtual_character", "new-id", null, "1.2.3.4");
    }

    // ──── 虚拟人物：更新 / 删除 ────

    @Test
    void updateCharacterMissingThrows404() {
        when(virtualCharacterRepo.findById("ghost")).thenReturn(Optional.empty());

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.updateCharacter("ghost", characterRequest("新名", null, null, null),
                        "admin", "1.2.3.4"));

        assertEquals(404, e.getCode());
        assertEquals("虚拟人物不存在", e.getMessage());
        verify(virtualCharacterRepo, never()).save(any());
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void updateCharacterUpdatesFieldsKeepsCreatedAtAndAudits() {
        VirtualCharacterDocument existing = new VirtualCharacterDocument();
        existing.setId("v1");
        existing.setName("旧名");
        existing.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        existing.setInterests(List.of("旧兴趣"));
        when(virtualCharacterRepo.findById("v1")).thenReturn(Optional.of(existing));
        when(virtualCharacterRepo.save(any(VirtualCharacterDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        VirtualCharacterDocument request = characterRequest("  新名  ", "沉稳",
                List.of("读书"), List.of("书友"));
        request.setDescription("新简介");

        VirtualCharacterDocument result = service.updateCharacter("v1", request, "admin", "1.2.3.4");

        assertAll(
                () -> assertEquals("v1", result.getId()),
                () -> assertEquals("新名", result.getName()),
                () -> assertEquals("沉稳", result.getPersonality()),
                () -> assertEquals(List.of("读书"), result.getInterests()),
                () -> assertEquals(List.of("书友"), result.getLabels()),
                () -> assertEquals("新简介", result.getDescription()),
                () -> assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0), result.getCreatedAt()),
                () -> assertNotNull(result.getUpdatedAt()));
        verify(auditService).record("admin", "character_update", "virtual_character", "v1", null, "1.2.3.4");
    }

    @Test
    void updateCharacterRejectsBlankNameBeforeSaving() {
        VirtualCharacterDocument existing = new VirtualCharacterDocument();
        existing.setId("v1");
        when(virtualCharacterRepo.findById("v1")).thenReturn(Optional.of(existing));

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.updateCharacter("v1", characterRequest("  ", null, null, null),
                        "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        verify(virtualCharacterRepo, never()).save(any());
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void deleteCharacterSuccessDeletesAndAudits() {
        VirtualCharacterDocument existing = new VirtualCharacterDocument();
        existing.setId("v1");
        when(virtualCharacterRepo.findById("v1")).thenReturn(Optional.of(existing));

        Map<String, Object> result = service.deleteCharacter("v1", "admin", "1.2.3.4");

        assertEquals(true, result.get("deleted"));
        verify(virtualCharacterRepo).deleteById("v1");
        verify(auditService).record("admin", "character_delete", "virtual_character", "v1", null, "1.2.3.4");
    }

    @Test
    void deleteCharacterMissingThrows404() {
        when(virtualCharacterRepo.findById("ghost")).thenReturn(Optional.empty());

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.deleteCharacter("ghost", "admin", "1.2.3.4"));

        assertEquals(404, e.getCode());
        assertEquals("虚拟人物不存在", e.getMessage());
        verify(virtualCharacterRepo, never()).deleteById(any());
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ──── 模拟配置：读取回退 ────

    @Test
    void getSimulationConfigFallsBackToDefaultsWithoutSaving() {
        when(simulationConfigRepo.findById(SimulationConfigDocument.DEFAULT_ID)).thenReturn(Optional.empty());

        SimulationConfigDocument config = service.getSimulationConfig();

        assertAll(
                () -> assertEquals(SimulationConfigDocument.DEFAULT_ID, config.getId()),
                () -> assertEquals(SimulationDefaults.THEMES.size(), config.getThemes().size()),
                () -> assertEquals(SimulationDefaults.PERSONALITIES.size(), config.getPersonalities().size()),
                () -> assertEquals(SimulationDefaults.THEMES.get(0), config.getThemes().get(0).getName()),
                () -> assertEquals(SimulationDefaults.PERSONALITIES.get(1),
                        config.getPersonalities().get(1).getName()),
                () -> assertTrue(config.getThemes().stream().allMatch(ConfigItem::isEnabled)),
                () -> assertTrue(config.getPersonalities().stream().allMatch(ConfigItem::isEnabled)),
                () -> assertEquals(0, config.getThemes().get(0).getSort()),
                () -> assertEquals(1, config.getPersonalities().get(1).getSort()),
                () -> assertNotNull(config.getUpdatedAt()));
        verify(simulationConfigRepo, never()).save(any());
    }

    @Test
    void getSimulationConfigReturnsPersistedDocument() {
        SimulationConfigDocument stored = new SimulationConfigDocument();
        stored.setId(SimulationConfigDocument.DEFAULT_ID);
        stored.setThemes(List.of(new ConfigItem("自定义主题", true, 0)));
        when(simulationConfigRepo.findById(SimulationConfigDocument.DEFAULT_ID))
                .thenReturn(Optional.of(stored));

        SimulationConfigDocument config = service.getSimulationConfig();

        assertSame(stored, config);
        verify(simulationConfigRepo, never()).save(any());
    }

    // ──── 模拟配置：PUT 校验 ────

    @Test
    void saveConfigRejectsEmptyThemes() {
        SimulationConfigDocument request = configWith(List.of(),
                List.of(new ConfigItem("乐观开朗自来熟", true, 0)));

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.saveSimulationConfig(request, "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        assertEquals("主题列表不能为空", e.getMessage());
        verifyNoInteractions(simulationConfigRepo, auditService);
    }

    @Test
    void saveConfigRejectsEmptyPersonalities() {
        SimulationConfigDocument request = configWith(List.of(new ConfigItem("书友初识", true, 0)), List.of());

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.saveSimulationConfig(request, "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        assertEquals("性格列表不能为空", e.getMessage());
        verifyNoInteractions(simulationConfigRepo, auditService);
    }

    @Test
    void saveConfigRejectsBlankItemName() {
        SimulationConfigDocument request = configWith(
                List.of(new ConfigItem("  ", true, 0)),
                List.of(new ConfigItem("乐观开朗自来熟", true, 0)));

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.saveSimulationConfig(request, "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        assertEquals("主题名称不能为空", e.getMessage());
        verifyNoInteractions(simulationConfigRepo, auditService);
    }

    @Test
    void saveConfigRejectsDuplicateNamesAfterTrim() {
        SimulationConfigDocument request = configWith(
                List.of(new ConfigItem("读书交流", true, 0), new ConfigItem(" 读书交流 ", true, 1)),
                List.of(new ConfigItem("乐观开朗自来熟", true, 0)));

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.saveSimulationConfig(request, "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        assertTrue(e.getMessage().contains("主题名称不能重复"), "实际：" + e.getMessage());
        assertTrue(e.getMessage().contains("读书交流"), "实际：" + e.getMessage());
        verifyNoInteractions(simulationConfigRepo, auditService);
    }

    @Test
    void saveConfigRejectsAllDisabledThemes() {
        SimulationConfigDocument request = configWith(
                List.of(new ConfigItem("书友初识", false, 0)),
                List.of(new ConfigItem("乐观开朗自来熟", true, 0)));

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.saveSimulationConfig(request, "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        assertEquals("主题至少保留一个启用项", e.getMessage());
        verifyNoInteractions(simulationConfigRepo, auditService);
    }

    @Test
    void saveConfigRejectsAllDisabledPersonalities() {
        SimulationConfigDocument request = configWith(
                List.of(new ConfigItem("书友初识", true, 0)),
                List.of(new ConfigItem("乐观开朗自来熟", false, 0)));

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.saveSimulationConfig(request, "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        assertEquals("性格至少保留一个启用项", e.getMessage());
        verifyNoInteractions(simulationConfigRepo, auditService);
    }

    // ──── 模拟配置：PUT 成功 ────

    @Test
    void saveConfigNormalizesSortAndTrimsNamesThenAudits() {
        SimulationConfigDocument request = configWith(
                List.of(new ConfigItem(" 主题A ", true, 4), new ConfigItem("主题B", false, 0)),
                List.of(new ConfigItem(" 性格A ", true, 0)));
        when(simulationConfigRepo.save(any(SimulationConfigDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SimulationConfigDocument saved = service.saveSimulationConfig(request, "admin", "1.2.3.4");

        assertAll(
                () -> assertEquals(SimulationConfigDocument.DEFAULT_ID, saved.getId()),
                () -> assertEquals("主题A", saved.getThemes().get(0).getName()),
                () -> assertEquals(4, saved.getThemes().get(0).getSort(), "显式 sort 保留"),
                () -> assertEquals("主题B", saved.getThemes().get(1).getName()),
                () -> assertEquals(1, saved.getThemes().get(1).getSort(), "缺省 sort 按数组下标"),
                () -> assertFalse(saved.getThemes().get(1).isEnabled()),
                () -> assertEquals("性格A", saved.getPersonalities().get(0).getName()),
                () -> assertNotNull(saved.getUpdatedAt()));
        verify(auditService).record("admin", "sim_config_save", "simulation_config", "default",
                "themes=2,personalities=1", "1.2.3.4");
    }

    // ──── 夹具 / 工具 ────

    private static VirtualCharacterDocument characterRequest(String name, String personality,
                                                             List<String> interests, List<String> labels) {
        VirtualCharacterDocument request = new VirtualCharacterDocument();
        request.setName(name);
        request.setPersonality(personality);
        request.setInterests(interests);
        request.setLabels(labels);
        return request;
    }

    private static SimulationConfigDocument configWith(List<ConfigItem> themes,
                                                       List<ConfigItem> personalities) {
        SimulationConfigDocument config = new SimulationConfigDocument();
        config.setThemes(themes);
        config.setPersonalities(personalities);
        return config;
    }
}
