package com.backend.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 16 项子技能词典 + 主题/性格配置 + 推荐训练映射（key 与前端 constants/subSkills.ts 严格一致）
public final class SubSkillConstants {

    private SubSkillConstants() {
    }

    public record SubSkillDef(String key, String cnName, String dimension) {
    }

    public record RecommendTemplate(String theme, String personality, String feed, String summary) {
    }

    public static final List<SubSkillDef> ALL = List.of(
            new SubSkillDef("filler_control", "填充词控制", "clarity"),
            new SubSkillDef("point_first", "观点先行", "clarity"),
            new SubSkillDef("concrete_wording", "用词具体", "clarity"),
            new SubSkillDef("claim_evidence", "观点-论据配对", "logicality"),
            new SubSkillDef("structure_linking", "结构连接", "logicality"),
            new SubSkillDef("self_consistency", "前后自洽", "logicality"),
            new SubSkillDef("emotion_naming", "情绪命名", "empathy_listening"),
            new SubSkillDef("paraphrase", "复述确认", "empathy_listening"),
            new SubSkillDef("empathic_followup", "共情追问", "empathy_listening"),
            new SubSkillDef("active_questioning", "主动提问", "interactivity"),
            new SubSkillDef("topic_driving", "话题推动", "interactivity"),
            new SubSkillDef("turn_giving", "发言权让渡", "interactivity"),
            new SubSkillDef("silence_handling", "冷场处理", "interactivity"),
            new SubSkillDef("less_hedging", "减少道歉退缩词", "relaxation"),
            new SubSkillDef("self_disclosure", "敢于自我表露", "relaxation"),
            new SubSkillDef("non_defensive", "被质疑不防御", "relaxation")
    );

    public static final List<String> KEYS = ALL.stream().map(SubSkillDef::key).toList();

    public static final Map<String, SubSkillDef> BY_KEY;

    public static final Map<String, String> DIM_LABELS = Map.of(
            "clarity", "清晰度",
            "logicality", "逻辑性",
            "empathy_listening", "共情倾听",
            "interactivity", "互动性",
            "relaxation", "松弛感"
    );

    public static final List<String> THEMES = List.of(
            "书友初识", "读书交流", "读后感分享", "书友论道", "茶歇闲聊"
    );

    public static final List<String> PERSONALITIES = List.of(
            "乐观开朗自来熟", "不善交际慢热", "幽默风趣社牛", "沉稳内敛观察者"
    );

    public static final Map<String, RecommendTemplate> RECOMMEND;

    static {
        Map<String, SubSkillDef> byKey = new LinkedHashMap<>();
        for (SubSkillDef def : ALL) {
            byKey.put(def.key(), def);
        }
        BY_KEY = byKey;

        Map<String, RecommendTemplate> rec = new LinkedHashMap<>();
        rec.put("filler_control", new RecommendTemplate("读后感分享", "沉稳内敛观察者",
                "最近的证据卡里“嗯、那个、就是”出现得比较频繁，压低了你表达的清晰度。",
                "每句话先想清楚再开口，用停顿代替填充词，说完一个意思再停。"));
        rec.put("point_first", new RecommendTemplate("书友论道", "幽默风趣社牛",
                "你可以在开头就把结论抛出来，让听众更快抓住重点。",
                "用“我的看法是……因为……”的句式，先说结论再展开理由。"));
        rec.put("concrete_wording", new RecommendTemplate("读后感分享", "不善交际慢热",
                "描述里可以多一点具体的人、事、细节，画面感会更强。",
                "把“挺好看的”换成具体情节、人物或感受，让表达更有画面。"));
        rec.put("claim_evidence", new RecommendTemplate("书友论道", "沉稳内敛观察者",
                "观点后面补上理由或例子，说服力会明显提升。",
                "每个核心观点都配一个“因为/比如/例如”，形成观点-论据配对。"));
        rec.put("structure_linking", new RecommendTemplate("读书交流", "沉稳内敛观察者",
                "用连接词把前后意思串起来，逻辑会更清楚。",
                "善用“首先/其次/所以/不过/比如”，把观点和例子连起来。"));
        rec.put("self_consistency", new RecommendTemplate("书友论道", "幽默风趣社牛",
                "表达前后保持一致，会让你的观点更可信。",
                "表达前先想好立场，举的例子要能支撑结论。"));
        rec.put("emotion_naming", new RecommendTemplate("茶歇闲聊", "不善交际慢热",
                "试试把感受直接命名出来，对方会更容易理解你。",
                "用“听起来你有点……/我现在有点……”说出情绪名称。"));
        rec.put("paraphrase", new RecommendTemplate("读书交流", "不善交际慢热",
                "先复述确认对方的意思，再回应，会让对话更顺畅。",
                "用“你是说……吗？”确认对方意思后，再给出自己的看法。"));
        rec.put("empathic_followup", new RecommendTemplate("茶歇闲聊", "不善交际慢热",
                "先接住对方的情绪，再追问一个细节，共情会更自然。",
                "用“我懂那种……后来呢？”把共情和追问连起来。"));
        rec.put("active_questioning", new RecommendTemplate("书友初识", "乐观开朗自来熟",
                "多抛开放式问题，把话题递给对方，对话就不容易冷下来。",
                "每轮尝试提一个开放式问题（什么/怎么/哪），避免只做陈述。"));
        rec.put("topic_driving", new RecommendTemplate("读书交流", "乐观开朗自来熟",
                "用过渡句把话题往前推，聊天节奏会更流畅。",
                "用“说到这个/对了/那接下来”等过渡词推动话题。"));
        rec.put("turn_giving", new RecommendTemplate("茶歇闲聊", "幽默风趣社牛",
                "记得把发言权交给对方，让对方也有表达空间。",
                "表达完加一句“你觉得呢/你呢？”，主动让渡发言权。"));
        rec.put("silence_handling", new RecommendTemplate("书友初识", "不善交际慢热",
                "遇到短暂冷场时，可以用轻松的话或问题把节奏接住。",
                "准备两句万能过渡：“哈哈，说到这个，你平时……？”“要不我们聊聊……”"));
        rec.put("less_hedging", new RecommendTemplate("书友论道", "沉稳内敛观察者",
                "“不好意思、可能、随便说说”这类退缩词，会削弱你表达的分量。",
                "把“不好意思打扰一下”换成“我有个想法想同步”，直接但有礼貌。"));
        rec.put("self_disclosure", new RecommendTemplate("读后感分享", "乐观开朗自来熟",
                "适当分享自己的真实经历和感受，能让对方更快靠近你。",
                "用“我最近/我以前/说实话……”带出一点个人经历，再回到话题。"));
        rec.put("non_defensive", new RecommendTemplate("书友论道", "沉稳内敛观察者",
                "面对不同意见时，先认可对方的一部分，再补充自己的看法。",
                "用“你说得有道理，同时我的做法是……”承接不同意见。"));
        RECOMMEND = rec;
    }

    public static boolean isValidSubSkill(String key) {
        return key != null && BY_KEY.containsKey(key);
    }

    public static String cnName(String key) {
        SubSkillDef def = BY_KEY.get(key);
        return def == null ? key : def.cnName();
    }

    public static Map<String, Object> dimensionLabelMap() {
        return new LinkedHashMap<>(DIM_LABELS);
    }
}
