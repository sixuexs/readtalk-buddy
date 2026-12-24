package com.backend.service;

import com.backend.entity.ChatMessageEntity;
import com.backend.entity.SimulationSessionEntity;
import com.backend.model.ApiException;
import com.backend.repository.ChatMessageRepository;
import com.backend.repository.SimulationSessionRepository;
import com.backend.util.Params;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 评分服务：按五维 / 16 子技能对用户发言做规则化校准
// 纯本地规则（不依赖大模型），保证断网、无 Key 时也能稳定出分；结果联动画像与提升计划
@Service
public class ScoringService {

    private static final int MIN_SCORE = 40;
    private static final int MAX_SCORE = 96;

    private static final List<String> FILLERS = List.of("嗯", "呃", "那个", "就是", "就是说", "怎么说呢", "这个");
    private static final List<String> POINT_MARKERS = List.of(
            "我觉得", "我认为", "我的看法", "总的来说", "其实", "说白了", "简单说", "我先说", "结论");
    private static final List<String> CONCRETE_MARKERS = List.of(
            "昨天", "今天", "上周", "那天", "当时", "上次", "我室友", "我同学", "我朋友", "我妈", "我爸",
            "这本书", "那本书", "作者", "主角", "情节", "结尾", "开头", "页");
    private static final List<String> EVIDENCE_MARKERS = List.of(
            "因为", "所以", "比如", "例如", "举个例子", "主要是", "原因是", "理由是", "这说明", "第一", "第二");
    private static final List<String> LINKERS = List.of(
            "首先", "其次", "然后", "接着", "另外", "不过", "因此", "总之", "换句话说", "另一方面", "最后");
    private static final List<String> STANCE_MARKERS = List.of(
            "我觉得", "我认为", "我更喜欢", "我不太喜欢", "对我来说", "我的判断", "我倾向于");
    private static final List<String> EMOTION_WORDS = List.of(
            "开心", "紧张", "难受", "兴奋", "担心", "害怕", "舒服", "踏实", "失落", "感动",
            "委屈", "释然", "焦虑", "温暖", "共鸣", "戳中", "心疼", "惊喜");
    private static final List<String> PARAPHRASE_MARKERS = List.of(
            "你是说", "你的意思", "我理解", "听起来", "也就是说", "换句话说", "我确认一下", "我总结一下");
    private static final List<String> QUESTION_MARKERS = List.of(
            "?", "？", "吗", "呢", "什么", "怎么", "为什么", "哪", "如何");
    private static final List<String> TOPIC_MARKERS = List.of(
            "说到这个", "对了", "接下来", "顺便", "说起来", "话说", "回到刚才", "那我们", "那不如");
    private static final List<String> TURN_MARKERS = List.of(
            "你呢", "你觉得", "你怎么看", "你平时", "你最近", "你们");
    private static final List<String> SILENCE_MARKERS = List.of(
            "哈哈", "嘿嘿", "嗯嗯", "要不", "不如", "开玩笑", "说回来", "轻松点");
    private static final List<String> HEDGING_WORDS = List.of(
            "不好意思", "抱歉", "打扰", "可能", "也许", "随便", "不太会", "说得不好", "见谅", "冒昧");
    private static final List<String> SELF_DISCLOSURE_MARKERS = List.of(
            "我最近", "我以前", "我平时", "我上次", "我小时候", "说实话", "我自己", "我曾经", "我一般");
    private static final List<String> NON_DEFENSIVE_MARKERS = List.of(
            "你说得对", "有道理", "确实", "理解你", "我明白", "同时", "不过我也", "我理解", "这点我同意", "你说的情况");

    // 每个子技能一句可直接套用的改写示例
    private static final Map<String, String> REWRITE_EXAMPLES = new LinkedHashMap<>();

    static {
        REWRITE_EXAMPLES.put("filler_control", "先说结论，用 0.5 秒停顿代替“嗯、那个、就是”。");
        REWRITE_EXAMPLES.put("point_first", "“我的看法是……，因为……。”");
        REWRITE_EXAMPLES.put("concrete_wording", "把“挺好看的”换成“结尾那段他站在雨里等，我读到这里停了好久”。");
        REWRITE_EXAMPLES.put("claim_evidence", "“我觉得这书值得读，比如第三章他把失败写得很具体。”");
        REWRITE_EXAMPLES.put("structure_linking", "“首先……，其次……，所以我才会有这种感觉。”");
        REWRITE_EXAMPLES.put("self_consistency", "先定立场：“我更喜欢前半本”，后面的例子都围绕这个判断。");
        REWRITE_EXAMPLES.put("emotion_naming", "“读到这里我有点难受，也说不上为什么。”");
        REWRITE_EXAMPLES.put("paraphrase", "“你是说，你觉得主角的选择太被动了，对吗？”");
        REWRITE_EXAMPLES.put("empathic_followup", "“我懂那种憋着说不出来的感觉，后来呢？”");
        REWRITE_EXAMPLES.put("active_questioning", "“你最喜欢里面哪一段？为什么是那一段？”");
        REWRITE_EXAMPLES.put("topic_driving", "“说到这个，我最近还读到一本很像的，要不要听听？”");
        REWRITE_EXAMPLES.put("turn_giving", "“这是我的感觉，你呢？你读的时候是什么反应？”");
        REWRITE_EXAMPLES.put("silence_handling", "“哈哈，说到这儿我突然想起个事——你平时会重读旧书吗？”");
        REWRITE_EXAMPLES.put("less_hedging", "把“不好意思我随便说说”换成“我有个想法，想跟你对一下”。");
        REWRITE_EXAMPLES.put("self_disclosure", "“说实话，我以前特别怕在读书会上发言，后来逼自己每次说一句。”");
        REWRITE_EXAMPLES.put("non_defensive", "“你说得有道理，同时我的感受是……。”");
    }

    private final ChatMessageRepository chatMessageRepository;
    private final SimulationSessionRepository sessionRepository;
    private final ProfileService profileService;
    private final PlanService planService;
    private final JsonUtil jsonUtil;
    private final PromptBuilder promptBuilder;

    public ScoringService(ChatMessageRepository chatMessageRepository,
                          SimulationSessionRepository sessionRepository,
                          ProfileService profileService,
                          PlanService planService,
                          JsonUtil jsonUtil,
                          PromptBuilder promptBuilder) {
        this.chatMessageRepository = chatMessageRepository;
        this.sessionRepository = sessionRepository;
        this.profileService = profileService;
        this.planService = planService;
        this.jsonUtil = jsonUtil;
        this.promptBuilder = promptBuilder;
    }

    /** 评分结果：分数、五维、16 子技能、完整评语 JSON */
    public record Result(int score,
                         Map<String, Integer> dimensions,
                         Map<String, Integer> subScores,
                         Map<String, Object> evaluation) {

        public Map<String, Object> toApiMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("score", score);
            map.put("dimensions", dimensions);
            map.put("dimensionLabels", SubSkillConstants.dimensionLabelMap());
            map.put("subScores", subScores);
            map.put("summary", evaluation.get("summary"));
            map.put("selfState", evaluation.get("selfState"));
            map.put("highlights", evaluation.get("highlights"));
            map.put("suggestions", evaluation.get("suggestions"));
            map.put("evidence", evaluation.get("evidence"));
            return map;
        }
    }

    // ──────────────────────── 对外入口 ────────────────────────

    /** 对指定会话评分并落库，联动刷新画像与计划任务回销 */
    @Transactional
    public Result scoreSession(SimulationSessionEntity session) {
        List<ChatMessageEntity> messages = chatMessageRepository
                .findBySessionIdOrderByOrderIndexAsc(session.getSessionId());
        List<String> userTexts = messages.stream()
                .filter(m -> "self".equals(m.getRole()))
                .map(m -> m.getContent() == null ? "" : m.getContent().trim())
                .filter(s -> !s.isEmpty())
                .toList();
        if (userTexts.isEmpty()) {
            throw new ApiException(400, "这场对话还没有你的发言，先聊几句再评分吧");
        }

        Result result = evaluate(userTexts, session.getTheme());
        long now = System.currentTimeMillis();

        session.setScore(result.score());
        session.setSubScoresJson(jsonUtil.write(result.subScores()));
        session.setEvaluationJson(jsonUtil.write(result.evaluation()));
        session.setScoredAt(now);
        session.setLastActivity(session.getLastActivity() == null ? now : Math.max(session.getLastActivity(), now));
        session.setSelfComment(Params.str(result.evaluation().get("summary"), ""));
        if (Params.isBlank(session.getSelfState())) {
            session.setSelfState(Params.str(result.evaluation().get("selfState"), ""));
        }
        sessionRepository.save(session);

        // 画像聚合（徽章 / 评语 / 周目标）与计划任务回销
        profileService.refreshAll();
        planService.onSessionScored(session);
        return result;
    }

    /** 纯计算：给定用户发言文本，输出五维与 16 子技能分数 */
    public Result evaluate(List<String> userTexts, String theme) {
        List<String> texts = new ArrayList<>();
        for (String t : userTexts) {
            if (t != null && !t.isBlank()) {
                texts.add(t.trim());
            }
        }
        if (texts.isEmpty()) {
            throw new ApiException(400, "没有可评分的发言内容");
        }

        int n = texts.size();
        int totalChars = texts.stream().mapToInt(String::length).sum();
        int avgLen = (int) Math.round(totalChars / (double) n);

        long fillerTotal = texts.stream().mapToLong(t -> Params.countAny(t, FILLERS)).sum();
        long hedgingTotal = texts.stream().mapToLong(t -> Params.countAny(t, HEDGING_WORDS)).sum();
        double fillerAvg = fillerTotal / (double) n;
        double hedgingAvg = hedgingTotal / (double) n;

        double pointRatio = ratio(texts, POINT_MARKERS);
        double concreteRatio = ratio(texts, CONCRETE_MARKERS);
        double evidenceRatio = ratio(texts, EVIDENCE_MARKERS);
        double stanceRatio = ratio(texts, STANCE_MARKERS);
        double emotionRatio = ratio(texts, EMOTION_WORDS);
        double paraphraseRatio = ratio(texts, PARAPHRASE_MARKERS);
        double questionRatio = ratio(texts, QUESTION_MARKERS);
        double topicRatio = ratio(texts, TOPIC_MARKERS);
        double turnRatio = ratio(texts, TURN_MARKERS);
        double silenceRatio = ratio(texts, SILENCE_MARKERS);
        double selfDisclosureRatio = ratio(texts, SELF_DISCLOSURE_MARKERS);
        double nonDefensiveRatio = ratio(texts, NON_DEFENSIVE_MARKERS);

        double linkerAvg = texts.stream()
                .mapToDouble(t -> Params.countAny(t, LINKERS))
                .average().orElse(0);
        double followupRatio = texts.stream()
                .filter(t -> Params.containsAny(t, EMOTION_WORDS) && Params.containsAny(t, QUESTION_MARKERS))
                .count() / (double) n;

        Map<String, Integer> subScores = new LinkedHashMap<>();
        subScores.put("filler_control", clamp(90 - (int) Math.round(fillerAvg * 10)));
        subScores.put("point_first", clamp((int) Math.round(58 + pointRatio * 38)));
        subScores.put("concrete_wording", clamp((int) Math.round(50 + concreteRatio * 30 + Math.min(12, avgLen / 6.0))));
        subScores.put("claim_evidence", clamp((int) Math.round(55 + evidenceRatio * 38)));
        subScores.put("structure_linking", clamp((int) Math.round(58 + linkerAvg * 14)));
        subScores.put("self_consistency", clamp((int) Math.round(66 + stanceRatio * 24 + (n >= 4 ? 4 : 0))));
        subScores.put("emotion_naming", clamp((int) Math.round(58 + emotionRatio * 36)));
        subScores.put("paraphrase", clamp((int) Math.round(52 + paraphraseRatio * 44)));
        subScores.put("empathic_followup", clamp((int) Math.round(55 + followupRatio * 45)));
        subScores.put("active_questioning", clamp((int) Math.round(52 + questionRatio * 44)));
        subScores.put("topic_driving", clamp((int) Math.round(55 + topicRatio * 40)));
        subScores.put("turn_giving", clamp((int) Math.round(52 + turnRatio * 44)));
        subScores.put("silence_handling", clamp((int) Math.round(60 + silenceRatio * 32)));
        subScores.put("less_hedging", clamp(90 - (int) Math.round(hedgingAvg * 12)));
        subScores.put("self_disclosure", clamp((int) Math.round(55 + selfDisclosureRatio * 40)));
        subScores.put("non_defensive", clamp((int) Math.round(60 + nonDefensiveRatio * 34)));

        Map<String, Integer> dims = dimensions(subScores, avgLen, n);
        // 回合数与内容量加分：聊得更久、说得更实，综合分才更高
        int depthBonus = (n >= 4 ? Math.min(5, (n - 3) * 2) : 0) + (totalChars >= 100 ? 2 : 0);
        int overall = clamp((int) Math.round(dims.values().stream().mapToInt(Integer::intValue).average().orElse(60))
                + depthBonus);

        Map<String, Object> evaluation = buildEvaluation(overall, dims, subScores, texts, theme, avgLen,
                (int) fillerTotal, (int) hedgingTotal);
        return new Result(overall, dims, subScores, evaluation);
    }

    // ──────────────────────── 计算细节 ────────────────────────

    private Map<String, Integer> dimensions(Map<String, Integer> sub, int avgLen, int messageCount) {
        int penalty = (avgLen < 12 ? 3 : 0) + (messageCount < 3 ? 6 : 0);
        Map<String, Integer> dims = new LinkedHashMap<>();
        dims.put("clarity", clamp(avg(sub, "filler_control", "point_first", "concrete_wording") - penalty));
        dims.put("logicality", clamp(avg(sub, "claim_evidence", "structure_linking", "self_consistency") - penalty));
        dims.put("empathyListening", clamp(avg(sub, "emotion_naming", "paraphrase", "empathic_followup") - penalty));
        dims.put("interactivity", clamp(avg(sub, "active_questioning", "topic_driving", "turn_giving", "silence_handling")
                - penalty));
        dims.put("relaxation", clamp(avg(sub, "less_hedging", "self_disclosure", "non_defensive") - penalty));
        return dims;
    }

    private int avg(Map<String, Integer> sub, String... keys) {
        int sum = 0;
        for (String key : keys) {
            sum += sub.getOrDefault(key, 60);
        }
        return (int) Math.round(sum / (double) keys.length);
    }

    /**
     * 覆盖率：命中该动作的发言占比，但不过度惩罚“只在部分轮次做到”的好表现。
     * 取平方根把 1/4 覆盖率提到 0.5，避免一场正常对话被压到及格线附近。
     */
    private double ratio(List<String> texts, List<String> tokens) {
        long hit = texts.stream().filter(t -> Params.containsAny(t, tokens)).count();
        return Math.sqrt(hit / (double) texts.size());
    }

    private int clamp(int value) {
        return Params.clamp(value, MIN_SCORE, MAX_SCORE);
    }

    private Map<String, Object> buildEvaluation(int overall,
                                                Map<String, Integer> dims,
                                                Map<String, Integer> subScores,
                                                List<String> texts,
                                                String theme,
                                                int avgLen,
                                                int fillerCount,
                                                int hedgingCount) {
        List<String> sorted = new ArrayList<>(SubSkillConstants.KEYS);
        sorted.sort(Comparator.comparingInt(k -> subScores.getOrDefault(k, 60)));
        List<String> weak = sorted.subList(0, Math.min(3, sorted.size()));
        List<String> strong = new ArrayList<>(sorted);
        strong.sort(Comparator.comparingInt((String k) -> subScores.getOrDefault(k, 60)).reversed());
        List<String> top = strong.subList(0, Math.min(3, strong.size()));

        List<Map<String, Object>> evidence = new ArrayList<>();
        for (String key : weak) {
            int score = subScores.getOrDefault(key, 60);
            SubSkillConstants.SubSkillDef def = SubSkillConstants.BY_KEY.get(key);
            SubSkillConstants.RecommendTemplate rec = SubSkillConstants.RECOMMEND.get(key);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("subSkill", key);
            item.put("cnName", SubSkillConstants.cnName(key));
            item.put("dimension", def == null ? "" : def.dimension());
            item.put("dimensionLabel", def == null ? "" : SubSkillConstants.DIM_LABELS.getOrDefault(def.dimension(), ""));
            item.put("score", score);
            item.put("quote", pickQuote(texts, key));
            item.put("issue", issueOf(score));
            item.put("suggestion", rec == null ? "" : rec.summary());
            item.put("rewrite", REWRITE_EXAMPLES.getOrDefault(key, ""));
            evidence.add(item);
        }

        List<Map<String, Object>> highlights = new ArrayList<>();
        for (String key : top) {
            int score = subScores.getOrDefault(key, 60);
            if (score < 70) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("subSkill", key);
            item.put("cnName", SubSkillConstants.cnName(key));
            item.put("score", score);
            item.put("comment", "这一项撑住了对话的节奏，继续保持。");
            highlights.add(item);
        }

        List<String> suggestions = new ArrayList<>();
        for (String key : weak) {
            SubSkillConstants.RecommendTemplate rec = SubSkillConstants.RECOMMEND.get(key);
            suggestions.add("「" + SubSkillConstants.cnName(key) + "」" + subScores.getOrDefault(key, 60) + " 分："
                    + (rec == null ? "" : rec.summary()));
        }

        String summary = "这场「" + Params.str(theme, "读书交流") + "」对话，你说了 " + texts.size() + " 轮、约 "
                + texts.stream().mapToInt(String::length).sum() + " 字，综合 " + overall + " 分。"
                + "最稳的是「" + SubSkillConstants.cnName(top.get(0)) + "」（" + subScores.getOrDefault(top.get(0), 60) + " 分），"
                + "最值得先突破的是「" + SubSkillConstants.cnName(weak.get(0)) + "」（"
                + subScores.getOrDefault(weak.get(0), 60) + " 分）。下次可以试试："
                + (SubSkillConstants.RECOMMEND.get(weak.get(0)) == null ? "" : SubSkillConstants.RECOMMEND.get(weak.get(0)).summary());

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("messageCount", texts.size());
        stats.put("avgLength", avgLen);
        stats.put("fillerCount", fillerCount);
        stats.put("hedgingCount", hedgingCount);
        stats.put("questionCount", texts.stream().mapToInt(t -> Params.countAny(t, List.of("?", "？"))).sum());

        Map<String, Object> evaluation = new LinkedHashMap<>();
        evaluation.put("clarity", dims.get("clarity"));
        evaluation.put("logicality", dims.get("logicality"));
        evaluation.put("empathyListening", dims.get("empathyListening"));
        evaluation.put("interactivity", dims.get("interactivity"));
        evaluation.put("relaxation", dims.get("relaxation"));
        evaluation.put("overall", overall);
        evaluation.put("summary", summary);
        evaluation.put("selfState", selfStateOf(dims));
        evaluation.put("highlights", highlights);
        evaluation.put("suggestions", suggestions);
        evaluation.put("evidence", evidence);
        evaluation.put("stats", stats);
        return evaluation;
    }

    private String selfStateOf(Map<String, Integer> dims) {
        int relaxation = dims.getOrDefault("relaxation", 60);
        int interactivity = dims.getOrDefault("interactivity", 60);
        if (relaxation >= 82 && interactivity >= 76) {
            return "放松自然";
        }
        if (relaxation >= 72) {
            return "基本松弛";
        }
        if (relaxation <= 60) {
            return "略显紧绷";
        }
        return "状态平稳";
    }

    private String issueOf(int score) {
        if (score < 58) {
            return "这一项在这场对话里几乎没有出现，对方很难接收到。";
        }
        if (score < 70) {
            return "偶尔出现，但还不够稳定，换个场景容易丢。";
        }
        if (score < 80) {
            return "基本能做到，表达上还可以更自然一点。";
        }
        return "表现稳定，已经是你的可用动作了。";
    }

    /** 挑一条最能暴露该子技能短板的原话作为证据（引用的都是用户自己的发言） */
    private String pickQuote(List<String> texts, String key) {
        String chosen = texts.get(0);
        int best = -1;
        for (String t : texts) {
            int weight;
            switch (key) {
                case "filler_control", "less_hedging" -> weight = Params.countAny(t, key.equals("filler_control")
                        ? FILLERS : HEDGING_WORDS);
                case "active_questioning", "paraphrase", "turn_giving", "empathic_followup", "topic_driving" ->
                        weight = Params.containsAny(t, QUESTION_MARKERS) ? -1 : t.length();
                case "concrete_wording", "self_disclosure", "emotion_naming" -> weight = t.length();
                default -> weight = t.length() + Params.countAny(t, STANCE_MARKERS);
            }
            if (weight > best) {
                best = weight;
                chosen = t;
            }
        }
        return Params.truncate(chosen, 42);
    }

    /** 供 /api/simulation/score 与前端展示用的简短提示语 */
    public String tipFor(String subSkill) {
        SubSkillConstants.RecommendTemplate rec = SubSkillConstants.RECOMMEND.get(subSkill);
        return rec == null ? "先把这个动作练成习惯。" : rec.summary();
    }

    /** 计划任务成功后的人设化提示（保留给后续扩展使用） */
    public String personaTip(String personality) {
        return "你的对话搭档是「" + promptBuilder.personaName(personality) + "」";
    }
}
