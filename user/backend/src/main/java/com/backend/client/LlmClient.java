package com.backend.client;

import com.backend.config.LlmProperties;
import com.backend.model.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 大模型客户端：OpenAI 兼容 Chat Completions
// 默认硅基流动 Qwen3.5-4B，也可通过 llm.provider=modelscope 切到魔搭；未配置 Key 时 isEnabled() 为 false，由业务层走本地模板回复
@Component
public class LlmClient {

    public record LlmMessage(String role, String content) {
    }

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);
    private static final MediaType JSON_UTF8 = new MediaType("application", "json", StandardCharsets.UTF_8);

    private final LlmProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public LlmClient(LlmProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        int connectSeconds = Math.max(1, properties.getConnectTimeoutSeconds() == null ? 10 : properties.getConnectTimeoutSeconds());
        int readSeconds = Math.max(1, properties.getReadTimeoutSeconds() == null ? 60 : properties.getReadTimeoutSeconds());
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectSeconds * 1000);
        factory.setReadTimeout(readSeconds * 1000);
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @PostConstruct
    void logMode() {
        log.info("大模型调用模式：{}", modeDescription());
    }

    /** 配置的 provider 名称（小写）：siliconflow / modelscope / local */
    public String providerName() {
        String p = properties.getProvider();
        return p == null || p.isBlank() ? "siliconflow" : p.trim().toLowerCase();
    }

    private LlmProperties.Provider activeProvider() {
        return switch (providerName()) {
            case "siliconflow" -> properties.getSiliconflow();
            case "modelscope" -> properties.getModelscope();
            default -> null;
        };
    }

    /** 是否启用远程大模型（provider 非 local 且对应 Key 已配置） */
    public boolean isEnabled() {
        LlmProperties.Provider p = activeProvider();
        return p != null
                && p.getApiKey() != null && !p.getApiKey().isBlank()
                && p.getBaseUrl() != null && !p.getBaseUrl().isBlank()
                && p.getModel() != null && !p.getModel().isBlank();
    }

    /** 当前生效的模型名（未启用时返回 local-template） */
    public String activeModel() {
        LlmProperties.Provider p = activeProvider();
        return isEnabled() && p != null ? p.getModel() : "local-template";
    }

    /** 给状态接口/日志用的描述（不包含密钥） */
    public String modeDescription() {
        String provider = providerName();
        LlmProperties.Provider p = activeProvider();
        if (p == null) {
            return "local（本地规则模板回复）";
        }
        if (isEnabled()) {
            return provider + " / " + p.getModel();
        }
        String envName = "modelscope".equals(provider) ? "MODELSCOPE_API_KEY" : "SILICONFLOW_API_KEY";
        return "local（未检测到环境变量 " + envName + "，自动降级为本地规则模板回复）";
    }

    /**
     * 调用 Chat Completions，返回助手回复文本。
     * 失败时抛出 ApiException(502)，由调用方决定是否降级为本地模板。
     */
    public String chat(List<LlmMessage> messages) {
        Integer configured = properties.getMaxTokens();
        return chat(messages, configured == null ? 256 : configured);
    }

    /** 同上，但可单独指定 max_tokens（顾问类长回答需要更大预算） */
    public String chat(List<LlmMessage> messages, int maxTokens) {
        if (!isEnabled()) {
            throw new ApiException(503, "未配置大模型密钥，已切换本地回复");
        }
        LlmProperties.Provider p = activeProvider();
        String baseUrl = p.getBaseUrl().trim().replaceAll("/+$", "");
        String url = baseUrl + "/chat/completions";

        List<Map<String, String>> payloadMessages = new ArrayList<>();
        for (LlmMessage m : messages) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("role", m.role());
            item.put("content", m.content());
            payloadMessages.add(item);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", p.getModel());
        body.put("messages", payloadMessages);
        body.put("max_tokens", maxTokens);
        body.put("temperature", properties.getTemperature() == null ? 0.85 : properties.getTemperature());
        body.put("stream", false);
        if (properties.getEnableThinking() != null) {
            body.put("enable_thinking", properties.getEnableThinking());
        }

        try {
            String payload = objectMapper.writeValueAsString(body);
            String raw = restClient.post()
                    .uri(url)
                    .header("Authorization", "Bearer " + p.getApiKey().trim())
                    .contentType(JSON_UTF8)
                    .body(payload)
                    .retrieve()
                    .body(String.class);
            JsonNode root = objectMapper.readTree(raw == null ? "{}" : raw);
            String content = cleanReply(root.path("choices").path(0).path("message").path("content").asText(""));
            if (content.isBlank()) {
                throw new ApiException(502, "大模型返回内容为空");
            }
            return content;
        } catch (ApiException e) {
            throw e;
        } catch (RestClientResponseException e) {
            String detail = e.getResponseBodyAsString();
            if (detail.length() > 200) {
                detail = detail.substring(0, 200);
            }
            log.warn("大模型调用失败（{}）：HTTP {} {}", providerName(), e.getStatusCode().value(), detail);
            throw new ApiException(502, "大模型服务返回 " + e.getStatusCode().value());
        } catch (RestClientException e) {
            log.warn("大模型调用异常（{}）：{}", providerName(), e.getMessage());
            throw new ApiException(502, "大模型服务暂不可用：" + e.getMessage());
        } catch (Exception e) {
            log.warn("大模型响应解析失败（{}）：{}", providerName(), e.getMessage());
            throw new ApiException(502, "大模型响应解析失败");
        }
    }

    /** 流式调用：模型每吐出一个片段就回调一次，用于 SSE 边生成边展示 */
    public void streamChat(List<LlmMessage> messages, int maxTokens, java.util.function.Consumer<String> onDelta) {
        if (!isEnabled()) {
            throw new ApiException(503, "未配置大模型密钥，已切换本地回复");
        }
        LlmProperties.Provider p = activeProvider();
        String baseUrl = p.getBaseUrl().trim().replaceAll("/+$", "");
        String url = baseUrl + "/chat/completions";

        List<Map<String, String>> payloadMessages = new ArrayList<>();
        for (LlmMessage m : messages) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("role", m.role());
            item.put("content", m.content());
            payloadMessages.add(item);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", p.getModel());
        body.put("messages", payloadMessages);
        body.put("max_tokens", maxTokens);
        body.put("temperature", properties.getTemperature() == null ? 0.85 : properties.getTemperature());
        body.put("stream", true);
        if (properties.getEnableThinking() != null) {
            body.put("enable_thinking", properties.getEnableThinking());
        }

        try {
            String payload = objectMapper.writeValueAsString(body);
            restClient.post()
                    .uri(url)
                    .header("Authorization", "Bearer " + p.getApiKey().trim())
                    .contentType(JSON_UTF8)
                    .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_JSON)
                    .body(payload)
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new ApiException(502, "大模型服务返回 " + response.getStatusCode().value());
                        }
                        try (java.io.BufferedReader reader = new java.io.BufferedReader(
                                new java.io.InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (!line.startsWith("data:")) {
                                    continue;
                                }
                                String data = line.substring(5).trim();
                                if (data.isEmpty() || "[DONE]".equals(data)) {
                                    continue;
                                }
                                JsonNode node = objectMapper.readTree(data);
                                String delta = node.path("choices").path(0).path("delta").path("content").asText("");
                                if (!delta.isEmpty()) {
                                    onDelta.accept(delta);
                                }
                            }
                        }
                        return null;
                    });
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.warn("大模型流式调用失败（{}）：{}", providerName(), e.getMessage());
            throw new ApiException(502, "大模型流式服务暂不可用");
        }
    }

    /** 清理模型输出：去掉 <think> 段、说话人前缀、首尾引号与多余空白 */
    public static String cleanReply(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.replaceAll("(?s)<think>.*?</think>", "").trim();
        // 模型偶尔会加“老周：”或“【老周】”这种说话人标记，去掉后再落库展示
        s = s.replaceAll("^(?:老周|阿满|小书|沈默|我|对方)\\s*[：:]\\s*", "").trim();
        s = s.replaceAll("^【[^】]{1,6}】\\s*", "").trim();
        if (s.length() >= 2) {
            boolean doubleQuoted = s.startsWith("\"") && s.endsWith("\"");
            boolean cnQuoted = s.startsWith("“") && s.endsWith("”");
            if (doubleQuoted || cnQuoted) {
                s = s.substring(1, s.length() - 1).trim();
            }
        }
        return s;
    }
}
