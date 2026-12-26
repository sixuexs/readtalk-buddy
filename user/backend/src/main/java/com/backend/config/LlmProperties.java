package com.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

// 大模型配置（provider: siliconflow / modelscope / local）
@Component
@ConfigurationProperties(prefix = "llm")
@Data
public class LlmProperties {

    /** 模型提供方：siliconflow（默认）/ modelscope / local（强制本地规则回复） */
    private String provider = "siliconflow";

    /** 最大回复 token 数 */
    private Integer maxTokens = 256;

    /** 采样温度 */
    private Double temperature = 0.85;

    /** 连接超时（秒） */
    private Integer connectTimeoutSeconds = 10;

    /** 读取超时（秒） */
    private Integer readTimeoutSeconds = 60;

    /** 是否开启思考模式：Qwen3 系列设 false 可显著加快回复 */
    private Boolean enableThinking = false;

    private Provider siliconflow = new Provider();

    private Provider modelscope = new Provider();

    @Data
    public static class Provider {
        private String apiKey = "";
        private String baseUrl = "";
        private String model = "";
    }
}
