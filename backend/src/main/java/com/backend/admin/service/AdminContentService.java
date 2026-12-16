package com.backend.admin.service;

import com.backend.admin.model.AdminApiException;
import com.backend.constant.SimulationDefaults;
import com.backend.document.SimulationConfigDocument;
import com.backend.document.SimulationConfigDocument.ConfigItem;
import com.backend.document.VirtualCharacterDocument;
import com.backend.repository.SimulationConfigRepository;
import com.backend.repository.VirtualCharacterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 后台内容配置服务：虚拟人物 CRUD（与小程序共用 virtual_character 集合）+ 情景模拟配置读写
 * （simulation_config 单文档 id="default"）。
 *
 * <p>虚拟人物写操作校验 name（trim 后非空且 ≤64 字）后写入 created/updatedAt 并审计。
 * 模拟配置缺失时按 {@link SimulationDefaults} 在内存构建默认文档（不落库）；
 * 保存时校验两列表非空、名称非空白/不重复、各至少一个启用项，并规范化 name/sort。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminContentService {

    /** 人物名最大长度（trim 后按字符计）。 */
    public static final int MAX_CHARACTER_NAME_LENGTH = 64;

    private static final String TARGET_CHARACTER = "virtual_character";
    private static final String TARGET_SIM_CONFIG = "simulation_config";

    private final VirtualCharacterRepository virtualCharacterRepo;
    private final SimulationConfigRepository simulationConfigRepo;
    private final AdminAuditService auditService;

    // ==================== 虚拟人物 ====================

    /** 虚拟人物列表（createdAt 倒序）。 */
    public List<VirtualCharacterDocument> listCharacters() {
        List<VirtualCharacterDocument> list = virtualCharacterRepo.findAllByOrderByCreatedAtDesc();
        return list == null ? List.of() : list;
    }

    /** 新增虚拟人物：校验 name → 补齐空列表/时间戳 → 保存 → 审计。 */
    public VirtualCharacterDocument createCharacter(VirtualCharacterDocument request, String username, String ip) {
        String name = validateCharacterName(request == null ? null : request.getName());

        VirtualCharacterDocument doc = new VirtualCharacterDocument();
        doc.setName(name);
        doc.setPersonality(request == null ? null : request.getPersonality());
        doc.setInterests(nullToEmpty(request == null ? null : request.getInterests()));
        doc.setLabels(nullToEmpty(request == null ? null : request.getLabels()));
        doc.setDescription(request == null ? null : request.getDescription());

        LocalDateTime now = LocalDateTime.now();
        doc.setCreatedAt(now);
        doc.setUpdatedAt(now);

        VirtualCharacterDocument saved = saveCharacter(doc);
        auditService.record(username, "character_create", TARGET_CHARACTER, saved.getId(), null, ip);
        return saved;
    }

    /** 更新虚拟人物：校验存在（404）→ 同 name 校验 → 更新字段与 updatedAt → 保存 → 审计。 */
    public VirtualCharacterDocument updateCharacter(String id, VirtualCharacterDocument request,
                                                    String username, String ip) {
        VirtualCharacterDocument doc = requireCharacter(id);
        String name = validateCharacterName(request == null ? null : request.getName());

        doc.setName(name);
        doc.setPersonality(request == null ? null : request.getPersonality());
        doc.setInterests(nullToEmpty(request == null ? null : request.getInterests()));
        doc.setLabels(nullToEmpty(request == null ? null : request.getLabels()));
        doc.setDescription(request == null ? null : request.getDescription());
        doc.setUpdatedAt(LocalDateTime.now());

        VirtualCharacterDocument saved = saveCharacter(doc);
        auditService.record(username, "character_update", TARGET_CHARACTER, id, null, ip);
        return saved;
    }

    /** 删除虚拟人物：校验存在（404）→ 物理删除 → 审计。 */
    public Map<String, Object> deleteCharacter(String id, String username, String ip) {
        requireCharacter(id);
        virtualCharacterRepo.deleteById(id);
        auditService.record(username, "character_delete", TARGET_CHARACTER, id, null, ip);
        return Map.of("deleted", true);
    }

    // ==================== 模拟配置 ====================

    /**
     * 读取模拟配置：simulation_config 单文档存在则返回；缺失时按 {@link SimulationDefaults}
     * 在内存构建默认文档（不落库，保证小程序 /api/simulation/config 契约不变）。
     */
    public SimulationConfigDocument getSimulationConfig() {
        Optional<SimulationConfigDocument> found =
                simulationConfigRepo.findById(SimulationConfigDocument.DEFAULT_ID);
        if (found != null && found.isPresent()) {
            return found.get();
        }
        return defaultConfig();
    }

    /** 保存模拟配置：校验 + 规范化 → 覆盖单文档 → 审计。 */
    public SimulationConfigDocument saveSimulationConfig(SimulationConfigDocument request,
                                                         String username, String ip) {
        if (request == null) {
            throw new AdminApiException(400, "配置不能为空");
        }
        List<ConfigItem> themes = normalizeItems(request.getThemes(), "主题");
        List<ConfigItem> personalities = normalizeItems(request.getPersonalities(), "性格");

        SimulationConfigDocument doc = new SimulationConfigDocument();
        doc.setId(SimulationConfigDocument.DEFAULT_ID);
        doc.setThemes(themes);
        doc.setPersonalities(personalities);
        doc.setUpdatedAt(LocalDateTime.now());

        SimulationConfigDocument saved = simulationConfigRepo.save(doc);
        SimulationConfigDocument result = saved != null ? saved : doc;
        auditService.record(username, "sim_config_save", TARGET_SIM_CONFIG,
                SimulationConfigDocument.DEFAULT_ID,
                "themes=" + result.getThemes().size() + ",personalities=" + result.getPersonalities().size(),
                ip);
        return result;
    }

    // ──── 内部工具 ────

    /** 校验人物名：trim 后非空且 ≤64 字（否则 400）。 */
    private static String validateCharacterName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty() || name.length() > MAX_CHARACTER_NAME_LENGTH) {
            throw new AdminApiException(400, "人物名不能为空且不超过64字");
        }
        return name;
    }

    /** 空列表兜底（前端未传时存空列表而非 null）。 */
    private static List<String> nullToEmpty(List<String> values) {
        return values == null ? new ArrayList<>() : new ArrayList<>(values);
    }

    private VirtualCharacterDocument requireCharacter(String id) {
        Optional<VirtualCharacterDocument> found = virtualCharacterRepo.findById(id);
        if (found == null || found.isEmpty()) {
            throw new AdminApiException(404, "虚拟人物不存在");
        }
        return found.get();
    }

    private VirtualCharacterDocument saveCharacter(VirtualCharacterDocument doc) {
        VirtualCharacterDocument saved = virtualCharacterRepo.save(doc);
        return saved != null ? saved : doc;
    }

    /** 内存默认配置（不落库）。 */
    private static SimulationConfigDocument defaultConfig() {
        SimulationConfigDocument doc = new SimulationConfigDocument();
        doc.setId(SimulationConfigDocument.DEFAULT_ID);
        doc.setThemes(defaultItems(SimulationDefaults.THEMES));
        doc.setPersonalities(defaultItems(SimulationDefaults.PERSONALITIES));
        doc.setUpdatedAt(LocalDateTime.now());
        return doc;
    }

    private static List<ConfigItem> defaultItems(List<String> names) {
        List<ConfigItem> items = new ArrayList<>(names.size());
        for (int i = 0; i < names.size(); i++) {
            items.add(new ConfigItem(names.get(i), true, i));
        }
        return items;
    }

    /**
     * 规范化并校验配置项列表。
     *
     * <p>校验：非空、每项 name trim 后非空、同列表内 trim 后不重复、至少一项 enabled=true。
     * 规范化：name=trim；sort 取传入值，缺省（默认 0）时按数组下标。
     */
    private static List<ConfigItem> normalizeItems(List<ConfigItem> items, String label) {
        if (items == null || items.isEmpty()) {
            throw new AdminApiException(400, label + "列表不能为空");
        }

        List<ConfigItem> normalized = new ArrayList<>(items.size());
        Set<String> seen = new HashSet<>();
        boolean anyEnabled = false;

        for (int i = 0; i < items.size(); i++) {
            ConfigItem item = items.get(i);
            String name = item == null || item.getName() == null ? "" : item.getName().trim();
            if (name.isEmpty()) {
                throw new AdminApiException(400, label + "名称不能为空");
            }
            if (!seen.add(name)) {
                throw new AdminApiException(400, label + "名称不能重复：" + name);
            }

            int sort = item.getSort() != 0 ? item.getSort() : i;
            boolean enabled = item.isEnabled();
            if (enabled) {
                anyEnabled = true;
            }
            normalized.add(new ConfigItem(name, enabled, sort));
        }

        if (!anyEnabled) {
            throw new AdminApiException(400, label + "至少保留一个启用项");
        }
        return normalized;
    }
}
