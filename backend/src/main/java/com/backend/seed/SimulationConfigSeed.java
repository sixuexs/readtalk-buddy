package com.backend.seed;

import com.backend.constant.SimulationDefaults;
import com.backend.document.SimulationConfigDocument;
import com.backend.repository.SimulationConfigRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 模拟配置种子：仅在 simulation_config 文档缺失时写入默认选项，
 * 不覆盖后台已有编辑（与 VirtualCharacterSeed 同模式）。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SimulationConfigSeed {

    private final SimulationConfigRepository repo;

    @PostConstruct
    public void seed() {
        if (repo.existsById(SimulationConfigDocument.DEFAULT_ID)) {
            return;
        }
        SimulationConfigDocument doc = new SimulationConfigDocument();
        doc.setThemes(itemsOf(SimulationDefaults.THEMES));
        doc.setPersonalities(itemsOf(SimulationDefaults.PERSONALITIES));
        doc.setUpdatedAt(LocalDateTime.now());
        repo.save(doc);
        log.info("SimulationConfigSeed: 已写入默认模拟配置（{} 主题 / {} 性格）",
                SimulationDefaults.THEMES.size(), SimulationDefaults.PERSONALITIES.size());
    }

    private static List<SimulationConfigDocument.ConfigItem> itemsOf(List<String> names) {
        List<SimulationConfigDocument.ConfigItem> items = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            items.add(new SimulationConfigDocument.ConfigItem(names.get(i), true, i));
        }
        return items;
    }
}
