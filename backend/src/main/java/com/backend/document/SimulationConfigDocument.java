package com.backend.document;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 情景模拟配置（主题 × 角色性格）——后台可编辑，小程序 /api/simulation/config 读取。
 *
 * <p>单文档模式（id="default"）。文档缺失时 getConfig 回退 SimulationDefaults 硬编码值。
 */
@Document("simulation_config")
@Data
@NoArgsConstructor
public class SimulationConfigDocument {

    public static final String DEFAULT_ID = "default";

    @Id
    private String id = DEFAULT_ID;

    private List<ConfigItem> themes = new ArrayList<>();
    private List<ConfigItem> personalities = new ArrayList<>();

    private LocalDateTime updatedAt;

    @Data
    @NoArgsConstructor
    public static class ConfigItem {
        private String name;
        private boolean enabled = true;
        private int sort;

        public ConfigItem(String name, boolean enabled, int sort) {
            this.name = name;
            this.enabled = enabled;
            this.sort = sort;
        }
    }
}
