package com.backend.service;

import com.backend.client.LlmClient;
import com.backend.entity.ChatMessageEntity;
import com.backend.entity.SimulationSessionEntity;
import com.backend.util.Params;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 人设 prompt 构造 + 离线模板回复
// 大模型可用时由 Qwen3.5-4B 按人设生成；不可用时用这里的模板兜底，保证全链路照常运行
@Component
public class PromptBuilder {

    private static final String SELF_ROLE = "self";
    private static final String OTHER_ROLE = "other";

    private static final Map<String, List<String>> GREETING_TEMPLATES = new LinkedHashMap<>();
    private static final Map<String, List<String>> REPLY_TEMPLATES = new LinkedHashMap<>();
    private static final Map<String, String> PERSONA_NAMES = new LinkedHashMap<>();
    private static final Map<String, String> THEME_SCENES = new LinkedHashMap<>();

    static {
        PERSONA_NAMES.put("乐观开朗自来熟", "阿满");
        PERSONA_NAMES.put("不善交际慢热", "小书");
        PERSONA_NAMES.put("幽默风趣社牛", "老周");
        PERSONA_NAMES.put("沉稳内敛观察者", "沈默");

        GREETING_TEMPLATES.put("乐观开朗自来熟", List.of(
                "嗨！这边这边～我是阿满，逛书店能逛一下午的那种。今天聊「{theme}」，你最近在读什么呀？",
                "终于有人来啦！我叫阿满，见谁都自来熟。先说说你现在手边那本书，好看吗？",
                "你好你好！我是阿满，今天咱俩聊「{theme}」，我可期待了。你平时偏爱小说还是非虚构？"));
        GREETING_TEMPLATES.put("不善交际慢热", List.of(
                "你好……我是小书，第一次来这种读书活动，有点紧张。你先说说最近看的书吧？",
                "嗯，你好。我叫小书，跟不熟的人说话我容易卡壳。你……平时常看书吗？",
                "嗨，我是小书。刚在角落站了一会儿，还没想好怎么打招呼。你手上那本书，讲什么的？"));
        GREETING_TEMPLATES.put("幽默风趣社牛", List.of(
                "来了来了！我是老周，人称“行走的书单”。今天聊「{theme}」，你带什么书来砸场子？",
                "你好呀，我是老周。我的阅读量全靠嘴硬撑起来的。说吧，最近哪本书让你上头？",
                "总算等到人了！我是老周，聊书能聊到忘了时间。你今天想聊哪一本？"));
        GREETING_TEMPLATES.put("沉稳内敛观察者", List.of(
                "你好，我是沈默。刚看你在这排书架前站了一会儿，你平时偏好哪一类书？",
                "你好。我叫沈默，习惯先听别人说。今天「{theme}」，你先起个头吧。",
                "嗯，你好，我是沈默。平时我话不多，但听得认真。你最近读完的那本，印象最深的是什么？"));
        GREETING_TEMPLATES.put("default", List.of(
                "你好，很高兴认识你。今天想聊点什么？",
                "嗨，我是今天和你一起聊书的人。你最近在读什么？"));

        REPLY_TEMPLATES.put("乐观开朗自来熟", List.of(
                "「{quote}」——这个说法有意思！那你当时是怎么想的，能多说一点吗？",
                "听你这么说我都想立刻去读了！你最喜欢里面哪一段，为什么？",
                "哈哈我懂这种感觉！我上次读到一本也是这样。你平时还看同类型的吗？"));
        REPLY_TEMPLATES.put("不善交际慢热", List.of(
                "「{quote}」……我好像有点明白了。你是说，那种感觉很难讲清楚，对吗？",
                "嗯，我懂。我有时候也是这样，话到嘴边又咽回去。你后来是怎么做的？",
                "听你讲得挺具体的。我倒没想过这个角度，你能再说说那本书里的细节吗？"));
        REPLY_TEMPLATES.put("幽默风趣社牛", List.of(
                "「{quote}」，好家伙，这波我记下了。那按你的说法，这书得打几分？",
                "你这话说得，我差点把手里咖啡喷出来。说正经的，哪个情节最戳你？",
                "行，我承认被你说动了。那你觉得作者想表达的，跟你读到的一样吗？"));
        REPLY_TEMPLATES.put("沉稳内敛观察者", List.of(
                "「{quote}」。我注意到你用了这个词，背后应该有你自己的判断，能展开说说吗？",
                "嗯，我听到了。你更在意的是书里的观点，还是它带给你的感受？",
                "这个角度比较特别。你觉得作者是有意为之，还是读者自己补出来的？"));
        REPLY_TEMPLATES.put("default", List.of(
                "「{quote}」，我听到了。你愿意再多说一点吗？",
                "嗯，说下去。你当时是什么感受？",
                "这个点挺有意思的。你怎么看？"));

        THEME_SCENES.put("书友初识",
                "线下读书会的自由交流时间，只有你和一位刚认识的书友单独站在角落聊天，彼此还不熟悉，需要在几分钟内找到共同话题。");
        THEME_SCENES.put("读书交流",
                "只有你和一位书友两个人，聊最近在读的书，需要讲清自己的理解，也要接住对方的观点。");
        THEME_SCENES.put("读后感分享",
                "只有你和一位书友两个人，你刚讲完自己的读后感，正等对方回应，要把打动自己的段落讲得具体、有画面。");
        THEME_SCENES.put("书友论道",
                "只有你和一位读书口味不同的书友两个人，就某本书的观点产生分歧，需要在表达立场的同时不把对话聊崩。");
        THEME_SCENES.put("茶歇闲聊",
                "茶歇时间，只有你和一位书友两个人端着杯子闲聊，气氛轻松，需要用闲聊把话题自然递给对方。");
    }

    /** 人设 system prompt：约束 NPC 只做口语化短回复，推动用户多开口 */
    public String systemPrompt(String theme, String personality, String focusSubSkill, String name) {
        StringBuilder sb = new StringBuilder();
        sb.append("【硬性设定】现场只有你和用户两个人，一对一聊天，没有第三个人、没有主持人、没有围观者。\n");
        sb.append("你正在扮演一位读书会上的真实书友，和用户进行一对一的中文口语对话。\n");
        sb.append("你的名字：").append(name).append("。\n");
        sb.append("当前场景：").append(theme).append("——").append(sceneDescription(theme)).append("\n");
        sb.append("你的性格：").append(personality).append("。").append(personalityRule(personality)).append("\n");
        sb.append("对话要求：\n");
        sb.append("1. 只输出对方（也就是你）要说的一句口语回复，不要旁白、不要心理描写、不要动作说明、不要括号，也不要用“活动刚开始、现场气氛真好”这类场合描述开场。\n");
        sb.append("2. 每次回复 25~60 个汉字，自然、具体，像真人在聊天，不用书面语和排比句。\n");
        sb.append("3. 紧扣读书、书里的人物和情节；可以分享你读过的书名或片段，但不要编造真实书名以外的出版信息。\n");
        sb.append("4. 大多数时候先回应对方说的内容，再补一个开放式问题，把话头递回去，让用户多说。\n");
        sb.append("5. 不要自称 AI、不要提“模拟”“训练”“评分”，不要点评对方的表达技巧。\n");
        sb.append("6. 不要替用户说话，不要一次问两个以上问题，不要输出 JSON 或列表。\n");
        sb.append("7. 语气跟随性格：热情的人多用感叹和笑，慢热的人话短、有停顿感，幽默的人可以自嘲，沉稳的人句子平稳。\n");
        sb.append("8. 这场对话只有你和用户两个人，不要用“大家、你们、各位、朋友们”这类复数称呼，也不要描写围观人群、聚会场面或其他在场者。\n");
        sb.append("9. 称呼对方只用“你”，不要给用户起名字或外号；也不要自称“哥、姐、兄弟、老哥”，保持你自己的名字和身份。\n");
        if (Params.notBlank(focusSubSkill)) {
            sb.append("10. 这场对话对方在刻意练习「").append(SubSkillConstants.cnName(focusSubSkill))
                    .append("」，你可以多给他留出表达和提问的空间，但不要点破。\n");
        }
        return sb.toString();
    }

    /** 把历史消息拼成 OpenAI 兼容的多轮上下文 */
    public List<LlmClient.LlmMessage> conversation(String systemPrompt,
                                                   List<ChatMessageEntity> history,
                                                   int window) {
        List<LlmClient.LlmMessage> messages = new ArrayList<>();
        messages.add(new LlmClient.LlmMessage("system", systemPrompt));
        List<ChatMessageEntity> tail = history;
        if (window > 0 && history.size() > window) {
            tail = history.subList(history.size() - window, history.size());
        }
        for (ChatMessageEntity m : tail) {
            String role = SELF_ROLE.equals(m.getRole()) ? "user" : "assistant";
            String content = m.getContent() == null ? "" : m.getContent().trim();
            if (!content.isEmpty()) {
                messages.add(new LlmClient.LlmMessage(role, content));
            }
        }
        return messages;
    }

    /** 开场白提示词（配合 system prompt 使用） */
    public String greetingInstruction(SimulationSessionEntity session) {
        return "现在对话刚开始，请你作为「" + session.getPersonality() + "」的书友，主动开口说第一句话："
                + "自然打招呼，带上今天「" + session.getTheme() + "」的场景感，结尾问对方一个容易回答的小问题。"
                + "注意现场只有你和对方两个人，不要提“大家、其他人、围观的人”，也不要用“大家好”开头。"
                + "只输出这一句话。";
    }

    public String personaName(String personality) {
        String name = PERSONA_NAMES.get(personality == null ? "" : personality);
        if (name != null) {
            return name;
        }
        // 自定义性格：从性格字符串里取一个稳定的名字，避免每次换人设
        int hash = personality == null ? 0 : personality.hashCode();
        String[] pool = {"阿满", "小书", "老周", "沈默", "林间", "一页"};
        return pool[Math.abs(hash) % pool.length];
    }

    public String sceneDescription(String theme) {
        String scene = THEME_SCENES.get(theme == null ? "" : theme);
        if (scene != null) {
            return scene;
        }
        return "一场以「" + (theme == null ? "读书交流" : theme) + "」为主题的线下书友交流，你和对方刚坐下来聊天。";
    }

    public String scenarioTitle(String theme) {
        return (theme == null || theme.isBlank() ? "读书交流" : theme) + " · 情景模拟";
    }

    /** 离线开场白：按性格选模板，同性格按 sessionId 稳定轮换 */
    public String greetingFallback(String theme, String personality, String sessionId) {
        List<String> pool = GREETING_TEMPLATES.getOrDefault(personality, GREETING_TEMPLATES.get("default"));
        String tpl = pool.get(Math.abs((sessionId == null ? 0 : sessionId.hashCode())) % pool.size());
        return tpl.replace("{theme}", theme == null ? "读书交流" : theme);
    }

    /** 离线回复：承接用户内容 + 按性格追问，轮换避免复读 */
    public String replyFallback(String theme, String personality, String userText, int turn) {
        List<String> pool = REPLY_TEMPLATES.getOrDefault(personality, REPLY_TEMPLATES.get("default"));
        String quote = quote(userText);
        String tpl = pool.get(Math.abs(turn) % pool.size());
        String reply = tpl.replace("{quote}", quote);
        if (reply.contains("{quote}") && quote.isEmpty()) {
            reply = reply.replace("「{quote}」——", "").replace("「{quote}」，", "").replace("「{quote}」。", "");
        }
        return reply;
    }

    private String quote(String userText) {
        if (userText == null) {
            return "";
        }
        String cleaned = userText.replaceAll("\\s+", " ").trim();
        // 去掉句末标点，截取最有信息量的一小段
        cleaned = cleaned.replaceAll("[。！？!?，,；;：:]+$", "");
        return Params.truncate(cleaned, 16);
    }

    private String personalityRule(String personality) {
        if (personality == null) {
            return "像普通书友一样自然聊天。";
        }
        return switch (personality) {
            case "乐观开朗自来熟" -> "你热情、主动、爱笑，会先分享自己的感受，也很会夸人。";
            case "不善交际慢热" -> "你有点害羞，句子偏短，偶尔停顿，但一旦聊到书就愿意多说几句。";
            case "幽默风趣社牛" -> "你爱开玩笑、会自嘲，节奏快，但不会抢话抢到对方没机会说。";
            case "沉稳内敛观察者" -> "你语速平缓，先观察再回应，喜欢追问对方判断背后的理由。";
            default -> "保持这个人格设定下自然、稳定的说话方式。";
        };
    }

    /** 供 /api/simulation/scenario 使用的场景信息 */
    public Map<String, Object> scenarioInfo(String scenarioId, SimulationSessionEntity session) {
        Map<String, Object> map = new LinkedHashMap<>();
        String theme = session == null ? null : session.getTheme();
        String personality = session == null ? null : session.getPersonality();
        map.put("scenarioId", scenarioId);
        map.put("theme", theme == null ? "读书交流" : theme);
        map.put("personality", personality == null ? "" : personality);
        map.put("title", scenarioTitle(theme));
        map.put("description", sceneDescription(theme));
        return map;
    }
}
