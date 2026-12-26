package com.backend.service;

import com.backend.client.LlmClient;
import com.backend.model.dto.RelationCoachRequest;
import com.backend.util.Params;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

// 关系维护顾问：把关系图谱里的联系人档案送进大模型，生成维护建议并支持多轮追问
// 未配置 Key / 调用失败时自动降级为规则话术，保证页面始终有内容
@Service
public class RelationCoachService {

    private static final Logger log = LoggerFactory.getLogger(RelationCoachService.class);
    private static final int ADVICE_TOKENS = 900;
    private static final int ASK_TOKENS = 380;
    private static final int MAX_HISTORY = 8;
    /** 同一联系人的建议缓存 10 分钟，二次打开直接命中，避免重复付费与等待 */
    private static final long ADVICE_CACHE_MS = 10 * 60 * 1000L;

    private final Map<String, CacheEntry> adviceCache = new ConcurrentHashMap<>();
    /** 每个联系人一把生成锁，避免预热请求和用户点击同时调用模型 */
    private final Map<String, Object> generationLocks = new ConcurrentHashMap<>();

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    public RelationCoachService(LlmClient llmClient, ObjectMapper objectMapper) {
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
    }

    /** 首次打开顾问弹窗：一句话现状 + 3 条建议 + 开场话术 */
    public Map<String, Object> advice(RelationCoachRequest req) {
        Map<String, Object> cached = readCache(req);
        if (cached != null) {
            return cached;
        }
        String name = Params.str(req.getName(), "这位朋友");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contactName", name);
        result.put("mode", llmClient.isEnabled() ? llmClient.providerName() : "local");
        result.put("model", llmClient.activeModel());

        if (llmClient.isEnabled()) {
            try {
                List<LlmClient.LlmMessage> messages = new ArrayList<>();
                messages.add(new LlmClient.LlmMessage("system", adviceSystemPrompt()));
                messages.add(new LlmClient.LlmMessage("user", contactBrief(req)
                        + "\n请针对这位联系人，给出维护关系的建议。"));
                String raw = LlmClient.cleanReply(llmClient.chat(messages, ADVICE_TOKENS));
                Map<String, Object> parsed = parseAdvice(raw);
                if (parsed != null) {
                    String summary = Params.str(parsed.get("summary"), "").replace("用户", "你");
                    String opener = Params.str(parsed.get("opener"), "");
                    result.put("summary", summary.isBlank() ? defaultSummary(req) : summary);
                    result.put("advice", parsed.get("advice"));
                    result.put("opener", opener.isBlank() ? openerOf(req) : opener);
                    result.put("degraded", false);
                    return finish(req, result);
                }
                // 模型没按约定格式输出：退回本地规则建议，避免把整段 JSON 塞进卡片
                result.put("summary", "围绕「" + topicOf(req) + "」做一次轻量互动，就能把关系重新接上。");
                result.put("advice", localAdvice(req));
                result.put("opener", openerOf(req));
                result.put("degraded", false);
                return finish(req, result);
            } catch (Exception e) {
                // 落到下面的本地模板
            }
        }

        result.put("summary", "「" + name + "」亲密度 " + intimacyOf(req) + "%，"
                + daysText(req) + "建议先用低成本的方式重新建立联系。");
        result.put("advice", localAdvice(req));
        result.put("opener", openerOf(req));
        result.put("degraded", true);
        return result;
    }

    /**
     * 流式版：模型边生成边把「现状 / 建议 / 开场」推给前端，最后再发一份完整结果用于校准。
     * 事件名：meta（元信息）→ summary / advice / opener（增量）→ done（完整结果）或 degraded（本地兜底）
     */
    public void streamAdvice(RelationCoachRequest req, BiConsumer<String, Object> emit) {
        Map<String, Object> cached = readCache(req);
        if (cached != null) {
            emitCached(cached, emit);
            return;
        }

        String name = Params.str(req.getName(), "这位朋友");
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("contactName", name);
        meta.put("mode", llmClient.isEnabled() ? llmClient.providerName() : "local");
        meta.put("model", llmClient.activeModel());
        meta.put("degraded", !llmClient.isEnabled());
        meta.put("cached", false);
        emit.accept("meta", meta);

        if (!llmClient.isEnabled()) {
            emit.accept("degraded", degradedAdvice(req));
            return;
        }

        // 同一联系人的并发请求（例如页面预热 + 用户点击）只让第一个真正调模型，其余排队等缓存
        Object lock = generationLocks.computeIfAbsent(cacheKey(req), k -> new Object());
        synchronized (lock) {
            Map<String, Object> again = readCache(req);
            if (again != null) {
                emitCached(again, emit);
                return;
            }
            generateAdvice(req, emit);
        }
    }

    private void emitCached(Map<String, Object> cached, BiConsumer<String, Object> emit) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("contactName", cached.get("contactName"));
        meta.put("mode", cached.get("mode"));
        meta.put("model", cached.get("model"));
        meta.put("degraded", cached.get("degraded"));
        meta.put("cached", true);
        emit.accept("meta", meta);
        emit.accept("summary", cached.get("summary"));
        Object items = cached.get("advice");
        if (items instanceof List<?> list) {
            for (Object it : list) {
                emit.accept("advice", it);
            }
        }
        emit.accept("opener", cached.get("opener"));
        emit.accept("done", cached);
    }

    private void generateAdvice(RelationCoachRequest req, BiConsumer<String, Object> emit) {
        StreamState state = new StreamState();
        try {
            List<LlmClient.LlmMessage> messages = new ArrayList<>();
            messages.add(new LlmClient.LlmMessage("system", adviceSystemPrompt()));
            messages.add(new LlmClient.LlmMessage("user", contactBrief(req)
                    + "\n请针对这位联系人，给出维护关系的建议。"));
            llmClient.streamChat(messages, ADVICE_TOKENS, delta -> {
                synchronized (state) {
                    state.buffer.append(delta);
                    drainLines(state, emit);
                }
            });
            synchronized (state) {
                String rest = state.buffer.toString().trim();
                state.buffer.setLength(0);
                if (!rest.isEmpty()) {
                    applyLine(state, rest, emit);
                }
            }
        } catch (Exception e) {
            log.warn("顾问流式生成失败，改用本地模板：{}", e.getMessage());
            emit.accept("degraded", degradedAdvice(req));
            return;
        }

        Map<String, Object> full = buildFull(req, state);
        finish(req, full);
        emit.accept("done", full);
    }

    /** 流式缓冲里只要凑出完整一行就立刻解析并推给前端 */
    private void drainLines(StreamState state, BiConsumer<String, Object> emit) {
        int idx;
        while ((idx = state.buffer.indexOf("\n")) >= 0) {
            String line = state.buffer.substring(0, idx).trim();
            state.buffer.delete(0, idx + 1);
            if (!line.isEmpty()) {
                applyLine(state, line, emit);
            }
        }
    }

    private void applyLine(StreamState state, String line, BiConsumer<String, Object> emit) {
        Map<String, Object> parsed = classifyLine(line);
        if (parsed == null) {
            return;
        }
        switch (String.valueOf(parsed.get("kind"))) {
            case "summary" -> {
                String text = Params.str(parsed.get("text"), "").replace("用户", "你");
                if (!text.isBlank()) {
                    state.summary = text;
                    emit.accept("summary", text);
                }
            }
            case "advice" -> {
                Object item = parsed.get("item");
                if (item instanceof Map<?, ?> map && state.items.size() < 4) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> casted = (Map<String, Object>) map;
                    state.items.add(casted);
                    emit.accept("advice", casted);
                }
            }
            case "opener" -> {
                String text = Params.str(parsed.get("text"), "");
                if (!text.isBlank()) {
                    state.opener = text;
                    emit.accept("opener", text);
                }
            }
            default -> {
            }
        }
    }

    /** 流结束后组装完整结果：模型没给的字段用本地兜底补上 */
    private Map<String, Object> buildFull(RelationCoachRequest req, StreamState state) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contactName", Params.str(req.getName(), "这位朋友"));
        result.put("mode", llmClient.providerName());
        result.put("model", llmClient.activeModel());
        result.put("summary", state.summary.isBlank() ? defaultSummary(req) : state.summary);
        result.put("advice", state.items.size() >= 2 ? state.items : localAdvice(req));
        result.put("opener", state.opener.isBlank() ? openerOf(req) : state.opener);
        result.put("degraded", false);
        return result;
    }

    private Map<String, Object> degradedAdvice(RelationCoachRequest req) {
        String name = Params.str(req.getName(), "这位朋友");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contactName", name);
        result.put("mode", llmClient.isEnabled() ? llmClient.providerName() : "local");
        result.put("model", llmClient.activeModel());
        result.put("summary", "「" + name + "」亲密度 " + intimacyOf(req) + "%，"
                + daysText(req) + "建议先用低成本的方式重新建立联系。");
        result.put("advice", localAdvice(req));
        result.put("opener", openerOf(req));
        result.put("degraded", true);
        return result;
    }

    private static final class StreamState {
        private final StringBuilder buffer = new StringBuilder();
        private String summary = "";
        private String opener = "";
        private final List<Map<String, Object>> items = new ArrayList<>();
    }

    private record CacheEntry(long at, Map<String, Object> data) {
    }

    private String cacheKey(RelationCoachRequest req) {
        return Params.str(req.getId(), "") + "|" + Params.str(req.getName(), "") + "|"
                + intimacyOf(req) + "|" + daysOf(req) + "|"
                + String.join(",", safeList(req.getInterests())) + "|"
                + String.join(",", safeList(req.getLabels()));
    }

    private Map<String, Object> readCache(RelationCoachRequest req) {
        CacheEntry entry = adviceCache.get(cacheKey(req));
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() - entry.at() > ADVICE_CACHE_MS) {
            adviceCache.remove(cacheKey(req));
            return null;
        }
        return new LinkedHashMap<>(entry.data());
    }

    private Map<String, Object> finish(RelationCoachRequest req, Map<String, Object> result) {
        if (Boolean.FALSE.equals(result.get("degraded"))) {
            adviceCache.put(cacheKey(req), new CacheEntry(System.currentTimeMillis(), new LinkedHashMap<>(result)));
        }
        return result;
    }

    /** 弹窗里的追问：带上下文的短回答，偏具体话术 */
    public Map<String, Object> ask(RelationCoachRequest req) {
        String question = Params.str(req.getQuestion(), "").trim();
        if (question.isEmpty()) {
            throw new com.backend.model.ApiException(400, "先写下你想问的问题");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("mode", llmClient.isEnabled() ? llmClient.providerName() : "local");
        result.put("model", llmClient.activeModel());

        if (llmClient.isEnabled()) {
            try {
                List<LlmClient.LlmMessage> messages = new ArrayList<>();
                messages.add(new LlmClient.LlmMessage("system", askSystemPrompt(req)));
                List<RelationCoachRequest.Turn> history = req.getHistory() == null ? List.of() : req.getHistory();
                int from = Math.max(0, history.size() - MAX_HISTORY);
                for (RelationCoachRequest.Turn turn : history.subList(from, history.size())) {
                    String role = "assistant".equals(turn.getRole()) ? "assistant" : "user";
                    String content = Params.str(turn.getContent(), "").trim();
                    if (!content.isEmpty()) {
                        messages.add(new LlmClient.LlmMessage(role, content));
                    }
                }
                messages.add(new LlmClient.LlmMessage("user", question));
                String reply = LlmClient.cleanReply(llmClient.chat(messages, ASK_TOKENS));
                result.put("reply", reply.isBlank() ? localAskReply(req, question) : reply);
                result.put("degraded", false);
                return result;
            } catch (Exception e) {
                // 落到下面的本地模板
            }
        }

        result.put("reply", localAskReply(req, question));
        result.put("degraded", true);
        return result;
    }

    // ──────────────────────── prompt ────────────────────────

    private String adviceSystemPrompt() {
        return "你是「阅谈智伴」的关系维护顾问，服务对象是一位大三学生。你的建议要温和、具体、低成本可执行，"
                + "不要说空泛的鸡汤，不要提 AI、模型、算法、数据。\n"
                + "严格按下面的格式输出 5 行，每行用英文竖线 | 分隔字段，不要编号、不要 JSON、不要代码块、不要多余文字：\n"
                + "现状|一句话现状判断（30字以内）\n"
                + "建议|标题（4~6字）|一句可直接照做的做法（45字以内）\n"
                + "建议|标题|做法\n"
                + "建议|标题|做法\n"
                + "开场|一句可以直接发给对方的话（口语自然，40字以内，不要群发感）\n"
                + "注意：只输出这 5 行，字段顺序不要变，不要加解释或标题。";
    }

    private String askSystemPrompt(RelationCoachRequest req) {
        return "你是「阅谈智伴」的关系维护顾问，正在帮用户维护和「" + Params.str(req.getName(), "这位朋友")
                + "」的关系。\n" + contactBrief(req) + "\n"
                + "回答要求：口语化、直接给可用的说法或具体步骤，2~4 句，120 字以内；"
                + "如果用户在问怎么开口，就给一句能直接发出去的话；不要空泛、不要提 AI 或模型。";
    }

    private String contactBrief(RelationCoachRequest req) {
        StringBuilder sb = new StringBuilder();
        sb.append("联系人：").append(Params.str(req.getName(), "未知")).append("\n");
        sb.append("关系：").append(Params.str(req.getRelationType(), "朋友")).append("；亲密度 ")
                .append(intimacyOf(req)).append("%\n");
        sb.append("距离上次联系：").append(daysOf(req)).append(" 天\n");
        if (!safeList(req.getLabels()).isEmpty()) {
            sb.append("关系标签：").append(String.join("、", safeList(req.getLabels()))).append("\n");
        }
        if (Params.notBlank(req.getPersonality())) {
            sb.append("对方性格：").append(req.getPersonality()).append("\n");
        }
        if (!safeList(req.getInterests()).isEmpty()) {
            sb.append("共同话题：").append(String.join("、", safeList(req.getInterests()))).append("\n");
        }
        if (Params.notBlank(req.getNote())) {
            sb.append("备注 / 共同经历：").append(req.getNote()).append("\n");
        }
        sb.append("用户本人：大三学生，性格慢热、不太擅长主动开口，希望维护得自然不尴尬。");
        return sb.toString();
    }

    // ──────────────────────── 解析与本地降级 ────────────────────────

    private Map<String, Object> parseAdvice(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        Map<String, Object> parsed = parseAdviceLines(raw);
        return parsed != null ? parsed : parseAdviceJson(raw);
    }

    /** 单行分类：流式解析和整段解析共用一套规则 */
    private Map<String, Object> classifyLine(String line) {
        String s = line.trim()
                .replaceAll("^(?:-|\\*|•|·|>)\\s*", "")
                .replace("**", "")
                .trim();
        if (s.isEmpty() || s.startsWith("```")) {
            return null;
        }
        s = s.replace('｜', '|').replace('：', ':');
        String[] parts = s.split("\\|", 3);
        String head = parts[0].trim().replaceAll("[0-9.、)）\\s]", "");
        Map<String, Object> out = new LinkedHashMap<>();
        if (head.startsWith("现状") || head.startsWith("总结") || head.startsWith("summary")) {
            out.put("kind", "summary");
            out.put("text", parts.length > 1 ? parts[1].trim() : afterColon(s));
            return out;
        }
        if (head.startsWith("开场") || head.startsWith("opener")) {
            out.put("kind", "opener");
            out.put("text", parts.length > 1 ? parts[1].trim() : afterColon(s));
            return out;
        }
        String[] adviceParts = parts;
        if (head.startsWith("建议") || head.startsWith("advice")) {
            adviceParts = parts;
        } else if (s.matches("^[1-9１-９][.、)）].*") && parts.length >= 2) {
            // 「1. 标题|做法」这类带编号的旧格式
            adviceParts = new String[]{parts[0].replaceFirst("^[1-9１-９][.、)）]\\s*", ""), parts[1],
                    parts.length > 2 ? parts[2] : ""};
        } else {
            return null;
        }
        Map<String, Object> it = itemFromParts(adviceParts);
        if (it != null) {
            out.put("kind", "advice");
            out.put("item", it);
            return out;
        }
        return null;
    }

    /** 主解析：约定好「字段|字段」的纯文本格式，不依赖编号，避免 JSON 被截断后整段失效 */
    private Map<String, Object> parseAdviceLines(String raw) {
        String summary = "";
        String opener = "";
        List<Map<String, Object>> items = new ArrayList<>();
        for (String line : raw.split("\\r?\\n")) {
            // 去掉列表符号、markdown 加粗和多余空白，模型偶尔会自作主张加这些
            String s = line.trim()
                    .replaceAll("^(?:-|\\*|•|·|>)\\s*", "")
                    .replace("**", "")
                    .trim();
            if (s.isEmpty()) {
                continue;
            }
            s = s.replace('｜', '|').replace('：', ':');
            String[] parts = s.split("\\|", 3);
            String head = parts[0].trim().replaceAll("[0-9.、)）\\s]", "");
            if (head.startsWith("现状") || head.startsWith("总结") || head.startsWith("summary")) {
                if (parts.length > 1) {
                    summary = parts[1].trim();
                } else {
                    summary = afterColon(s);
                }
                continue;
            }
            if (head.startsWith("开场") || head.startsWith("opener")) {
                if (parts.length > 1) {
                    opener = parts[1].trim();
                } else {
                    opener = afterColon(s);
                }
                continue;
            }
            if (head.startsWith("建议") || head.startsWith("advice")) {
                Map<String, Object> it = itemFromParts(parts);
                if (it != null && items.size() < 4) {
                    items.add(it);
                }
            }
        }
        if (items.size() < 2) {
            // 兼容模型仍输出「1. 标题｜做法」这类旧格式
            Map<String, Object> numbered = parseNumberedLines(raw);
            if (numbered != null) {
                return numbered;
            }
            log.warn("顾问建议格式未识别，原始输出：{}", raw);
            return null;
        }
        Map<String, Object> parsed = new LinkedHashMap<>();
        parsed.put("summary", summary);
        parsed.put("advice", items);
        parsed.put("opener", opener);
        return parsed;
    }

    private Map<String, Object> parseNumberedLines(String raw) {
        String summary = "";
        String opener = "";
        List<Map<String, Object>> items = new ArrayList<>();
        for (String line : raw.split("\\r?\\n")) {
            String s = line.trim().replace("**", "").trim().replace('｜', '|');
            if (s.startsWith("现状") || s.startsWith("总结")) {
                summary = afterColon(s);
                continue;
            }
            if (s.startsWith("开场")) {
                opener = afterColon(s);
                continue;
            }
            String withoutNumber = s.replaceFirst("^[1-9１-９][.、)）]\\s*", "");
            if (!withoutNumber.equals(s)) {
                String[] parts = withoutNumber.split("\\|", 3);
                Map<String, Object> it = itemFromParts(parts);
                if (it != null && items.size() < 4) {
                    items.add(it);
                }
            }
        }
        if (items.size() < 2) {
            return null;
        }
        Map<String, Object> parsed = new LinkedHashMap<>();
        parsed.put("summary", summary);
        parsed.put("advice", items);
        parsed.put("opener", opener);
        return parsed;
    }

    private String afterColon(String line) {
        int idx = line.indexOf('：');
        if (idx < 0) {
            idx = line.indexOf(':');
        }
        return idx < 0 ? line.trim() : line.substring(idx + 1).trim();
    }

    /** 兼容模型仍输出 JSON 的情况 */
    private Map<String, Object> parseAdviceJson(String raw) {
        String json = raw.replaceAll("```json", "").replaceAll("```", "").trim();
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(json.substring(start, end + 1));
            String summary = root.path("summary").asText("").trim();
            String opener = root.path("opener").asText("").trim();
            List<Map<String, Object>> items = new ArrayList<>();
            JsonNode advice = root.path("advice");
            if (advice.isArray()) {
                for (JsonNode node : advice) {
                    String title = node.path("title").asText("").trim();
                    String content = node.path("content").asText("").trim();
                    if (!content.isEmpty()) {
                        items.add(item(title.isEmpty() ? "建议" : title, content));
                    }
                }
            }
            if (items.isEmpty()) {
                return null;
            }
            Map<String, Object> parsed = new LinkedHashMap<>();
            parsed.put("summary", summary);
            parsed.put("advice", items);
            parsed.put("opener", opener);
            return parsed;
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> item(String title, String content) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("title", title);
        map.put("content", content);
        return map;
    }

    /** 把一行拆出的字段整理成卡片：丢掉「建议 / 标题 / 做法」这类模板占位词 */
    private Map<String, Object> itemFromParts(String[] parts) {
        List<String> tokens = new ArrayList<>();
        for (String p : parts) {
            String t = p == null ? "" : p.trim();
            if (t.isEmpty() || t.matches("(?i)建议|advice|标题|title|做法")) {
                continue;
            }
            tokens.add(t);
        }
        if (tokens.isEmpty()) {
            return null;
        }
        if (tokens.size() == 1) {
            return item("建议", tokens.get(0));
        }
        String title = tokens.get(0);
        String content = String.join("，", tokens.subList(1, tokens.size()));
        return item(title.length() > 10 ? "建议" : title, content);
    }

    private List<Map<String, Object>> localAdvice(RelationCoachRequest req) {
        String topic = topicOf(req);
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(item("低门槛开场", "先发一句和「" + topic + "」有关的小事，不问“最近怎么样”，压力更小。"));
        items.add(item("给个由头", "分享一篇「" + topic + "」相关的文章或活动，顺手问对方感不感兴趣。"));
        if (daysOf(req) >= 30) {
            items.add(item("先破冰", "隔了 " + daysOf(req) + " 天，先用共同回忆开一句玩笑，别一上来就长篇大论。"));
        } else {
            items.add(item("留个尾巴", "聊到一半主动收尾，说下次继续，给下一次联系留个自然的由头。"));
        }
        return items;
    }

    private String localAskReply(RelationCoachRequest req, String question) {
        String topic = topicOf(req);
        if (question.contains("说什么") || question.contains("开场") || question.contains("第一句")) {
            return "可以试试：\"" + openerOf(req) + "\" 先发这一句，等对方回了再顺着「"
                    + topic + "」聊两句，不用一次说太多。";
        }
        if (question.contains("礼物") || question.contains("送")) {
            return "别送太贵重的，选和「" + topic + "」相关的小东西最自然，比如一本书、一杯咖啡，"
                    + "附一句“看到这个想起你”，比正式送礼压力小。";
        }
        if (question.contains("尴尬") || question.contains("冷场")) {
            return "先把期待放低：发一条不要求立刻回的消息，比如分享「" + topic + "」的小发现；"
                    + "对方回得短就顺势收尾，下次再找由头，不用硬撑。";
        }
        return "围绕「" + topic + "」找一个具体的小事开口，比如“刚看到 XX，想到你之前说过”，"
                + "比泛泛问候更容易接话；对方回应后先接住，再问一个轻问题就好。";
    }

    private String openerOf(RelationCoachRequest req) {
        String topic = topicOf(req);
        String name = Params.str(req.getName(), "");
        String prefix = name.isEmpty() ? "嗨" : "嗨，" + name;
        return prefix + "，刚看到一篇和「" + topic + "」有关的分享，突然想起你，最近还有在关注这方面吗？";
    }

    private String topicOf(RelationCoachRequest req) {
        List<String> interests = safeList(req.getInterests());
        if (!interests.isEmpty() && Params.notBlank(interests.get(0))) {
            return interests.get(0);
        }
        List<String> labels = safeList(req.getLabels());
        if (!labels.isEmpty() && Params.notBlank(labels.get(0))) {
            return labels.get(0);
        }
        return "日常";
    }

    private List<String> safeList(List<String> source) {
        if (source == null) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String s : source) {
            if (Params.notBlank(s)) {
                out.add(s.trim());
            }
        }
        return out;
    }

    private int intimacyOf(RelationCoachRequest req) {
        return req.getIntimacy() == null ? 0 : Params.clamp(req.getIntimacy(), 0, 100);
    }

    private int daysOf(RelationCoachRequest req) {
        return req.getLastContactDays() == null ? 0 : Math.max(0, req.getLastContactDays());
    }

    private String defaultSummary(RelationCoachRequest req) {
        return "「" + Params.str(req.getName(), "这位朋友") + "」亲密度 " + intimacyOf(req) + "%，"
                + daysText(req) + "先从一次轻量的互动开始。";
    }

    private String daysText(RelationCoachRequest req) {
        int days = daysOf(req);
        return days >= 30 ? "已经 " + days + " 天没联系，" : "最近联系不多，";
    }
}
