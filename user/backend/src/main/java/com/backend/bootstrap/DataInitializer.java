package com.backend.bootstrap;

import com.backend.entity.ChatMessageEntity;
import com.backend.entity.ContactEntity;
import com.backend.entity.DemoDocumentEntity;
import com.backend.entity.SimulationSessionEntity;
import com.backend.entity.UserProfileEntity;
import com.backend.entity.VirtualCharacterEntity;
import com.backend.repository.ChatMessageRepository;
import com.backend.repository.ContactRepository;
import com.backend.repository.DemoDocumentRepository;
import com.backend.repository.SimulationSessionRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.repository.VirtualCharacterRepository;
import com.backend.service.ProfileService;
import com.backend.service.PlanService;
import com.backend.service.ScoringService;
import com.backend.util.Avatars;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 种子数据：启动时灌入一份“已经用过几周”的演示数据；POST /api/demo/reset 可随时恢复
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserProfileRepository userProfileRepository;
    private final ContactRepository contactRepository;
    private final VirtualCharacterRepository characterRepository;
    private final SimulationSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final DemoDocumentRepository documentRepository;
    private final ScoringService scoringService;
    private final ProfileService profileService;
    private final PlanService planService;

    public DataInitializer(UserProfileRepository userProfileRepository,
                           ContactRepository contactRepository,
                           VirtualCharacterRepository characterRepository,
                           SimulationSessionRepository sessionRepository,
                           ChatMessageRepository messageRepository,
                           DemoDocumentRepository documentRepository,
                           ScoringService scoringService,
                           ProfileService profileService,
                           PlanService planService) {
        this.userProfileRepository = userProfileRepository;
        this.contactRepository = contactRepository;
        this.characterRepository = characterRepository;
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.documentRepository = documentRepository;
        this.scoringService = scoringService;
        this.profileService = profileService;
        this.planService = planService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userProfileRepository.count() > 0) {
            log.info("检测到已有数据，跳过种子数据初始化");
            return;
        }
        seed();
    }

    /** 清空并重新灌入种子数据，返回各表条数 */
    public Map<String, Object> reset() {
        messageRepository.deleteAll();
        sessionRepository.deleteAll();
        documentRepository.deleteAll();
        contactRepository.deleteAll();
        characterRepository.deleteAll();
        userProfileRepository.deleteAll();
        seed();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("reset", true);
        res.put("sessions", sessionRepository.count());
        res.put("messages", messageRepository.count());
        res.put("contacts", contactRepository.count());
        res.put("characters", characterRepository.count());
        res.put("documents", documentRepository.count());
        res.put("resetAt", System.currentTimeMillis());
        return res;
    }

    // ──────────────────────── 种子内容 ────────────────────────

    private void seed() {
        seedProfile();
        seedContacts();
        seedCharacters();
        List<SimulationSessionEntity> seeded = seedSessions();
        seedPlan();
        log.info("种子数据初始化完成：{} 场会话、{} 个联系人", seeded.size(), contactRepository.count());
    }

    private void seedProfile() {
        UserProfileEntity user = new UserProfileEntity();
        user.setUserId(ProfileService.DEFAULT_USER_ID);
        user.setDisplayName("杨礼静");
        user.setBiography("喜欢在书里找答案，也在练习把想法好好说出口。");
        user.setStatus("大三 · 网络工程");
        user.setAvatar(Avatars.selfAvatar());
        user.setPersonality("不善交际慢热");
        user.getInterests().addAll(List.of("阅读", "悬疑推理", "心理学", "跑步"));
        user.getLabels().addAll(List.of("慢热", "真诚", "爱思考"));
        userProfileRepository.save(user);
    }

    private void seedContacts() {
        List<ContactEntity> contacts = new ArrayList<>();
        contacts.add(contact("p1", "林小雅", "朋友", "幽默风趣社牛", 92, 1,
                List.of("篮球", "游戏", "旅行"), List.of("好友", "大学同学"), "大学室友，常一起运动"));
        contacts.add(contact("p2", "陈浩然", "朋友", "沉稳内敛观察者", 68, 12,
                List.of("阅读", "咖啡", "摄影"), List.of("好友", "书友"), "读书会认识"));
        contacts.add(contact("p3", "王阿姨", "家人", "温柔体贴", 85, 3,
                List.of("烹饪", "园艺", "广场舞"), List.of("家人", "母亲"), "母亲"));
        contacts.add(contact("p4", "王叔", "家人", "严肃寡言", 72, 18,
                List.of("钓鱼", "新闻", "象棋"), List.of("家人", "父亲"), "父亲"));
        contacts.add(contact("p5", "赵明", "同事", "务实高效", 45, 30,
                List.of("健身", "科技", "电影"), List.of("同事", "项目组"), "同项目组"));
        contacts.add(contact("p6", "孙悦", "同学", "慢热细腻", 55, 45,
                List.of("音乐", "画画"), List.of("同学", "高中"), "高中同学"));
        contacts.add(contact("p7", "郑十一", "朋友", "随和健谈", 38, 52,
                List.of("徒步", "摄影"), List.of("泛社交", "活动认识"), "户外活动认识"));
        contactRepository.saveAll(contacts);
    }

    private ContactEntity contact(String id, String name, String relationType, String personality,
                                  int intimacy, int lastContactDays, List<String> interests,
                                  List<String> labels, String note) {
        ContactEntity c = new ContactEntity();
        c.setId(id);
        c.setName(name);
        c.setRelationType(relationType);
        c.setCategory(intimacy >= 80 ? "核心圈" : intimacy >= 60 ? "成长圈" : "泛社交");
        c.setIntimacyScore(intimacy);
        c.setPersonality(personality);
        c.getInterests().addAll(interests);
        c.getLabels().addAll(labels);
        // note 暂存到 labels 之后没有独立字段，这里用 avatar + labels 提供档案展示所需信息
        c.setAvatarUrl(Avatars.otherAvatar(personality));
        c.setLastContactDays(lastContactDays);
        c.setWarningDismissed(Boolean.FALSE);
        c.setCreatedAt(System.currentTimeMillis());
        c.setNote(note);
        return c;
    }

    private void seedCharacters() {
        List<VirtualCharacterEntity> characters = new ArrayList<>();
        characters.add(character("vc-1", "陈浩然", "沉稳内敛观察者",
                List.of("阅读", "咖啡", "摄影"), List.of("书友", "慢热"),
                "读书会认识的工科男生，话不多，但每次都能问到一个让人想很久的问题。"));
        characters.add(character("vc-2", "林小雅", "幽默风趣社牛",
                List.of("篮球", "游戏", "旅行"), List.of("好友", "气氛担当"),
                "大学室友，自来熟，擅长把冷场救回来，和她聊天几乎不用想开场白。"));
        characters.add(character("vc-3", "孙悦", "不善交际慢热",
                List.of("音乐", "画画"), List.of("同学", "慢热"),
                "高中同学，喜欢安静的东西，熟悉之后会突然说出一句很戳人的话。"));
        characterRepository.saveAll(characters);
    }

    private VirtualCharacterEntity character(String id, String name, String personality,
                                             List<String> interests, List<String> labels, String description) {
        VirtualCharacterEntity c = new VirtualCharacterEntity();
        c.setId(id);
        c.setName(name);
        c.setPersonality(personality);
        c.getInterests().addAll(interests);
        c.getLabels().addAll(labels);
        c.setDescription(description);
        return c;
    }

    /** 3 场历史会话：高分 / 中等 / 待提升，全部走真实评分逻辑 */
    private List<SimulationSessionEntity> seedSessions() {
        List<SimulationSessionEntity> scored = new ArrayList<>();
        scored.add(seedConversation("sim-demo-01", "读书交流", "沉稳内敛观察者",
                LocalDate.now().atTime(9, 20), List.of(
                        new String[]{"other", "你好，我是沈默。刚看你在书架前站了一会儿，你最近在读什么？"},
                        new String[]{"self", "我最近在读《人类简史》，读到农业革命那一章，说实话有点被他说服了。"},
                        new String[]{"other", "那一章争议挺大的，你是被哪个论点打动的？"},
                        new String[]{"self", "我的看法是作者说得有道理：首先他换了个视角，其次他把代价算进去了，比如每天重复劳作；所以说到底，是进步被平均掉了。"},
                        new String[]{"other", "这个角度我以前没想过。那你会因此否定农业的价值吗？"},
                        new String[]{"self", "你是说代价被转嫁到个体身上了，对吗？我读那段的时候有点难受，哈哈，你呢，你怎么看？"},
                        new String[]{"other", "我更多是警惕，觉得任何“进步”都得问一句：谁在付代价。"},
                        new String[]{"self", "听起来你更在意被忽略的那部分人。这点我同意，说到这个，书里第 300 页那段我读了两遍，你最近还读到类似的讨论吗？"}
                )));
        scored.add(seedConversation("sim-demo-02", "读后感分享", "乐观开朗自来熟",
                LocalDate.now().minusDays(1).atTime(20, 40), List.of(
                        new String[]{"other", "嗨！这边这边～我是阿满。今天想分享哪本书？"},
                        new String[]{"self", "我想说说《活着》，看完挺难受的，缓了两天才缓过来。"},
                        new String[]{"other", "那本确实沉重。哪个片段最戳你？"},
                        new String[]{"self", "应该是福贵身边的人一个个离开吧，尤其是他儿子那段。"},
                        new String[]{"other", "嗯……你读的时候有没有想起自己的经历？"},
                        new String[]{"self", "有一点，我爷爷去世那阵子我也在想这些。你读的时候是什么感觉？"}
                )));
        scored.add(seedConversation("sim-demo-03", "书友初识", "幽默风趣社牛",
                LocalDate.now().minusDays(2).atTime(19, 10), List.of(
                        new String[]{"other", "来了来了！我是老周，人送外号“行走的书单”。你平时看哪一类？"},
                        new String[]{"self", "嗯，那个，我平时不太看书，就是随便翻翻。"},
                        new String[]{"other", "随便翻翻也是翻啊，总有一本让你停下来的吧？"},
                        new String[]{"self", "可能就是，那个，小说吧，也说不太清楚。"},
                        new String[]{"other", "哈哈没事，慢慢想。最近有没有哪本让你想一口气读完的？"},
                        new String[]{"self", "不好意思，我不太会说这些。"}
                )));
        return scored;
    }

    private SimulationSessionEntity seedConversation(String sessionId, String theme, String personality,
                                                     LocalDateTime firstMessageTime, List<String[]> messages) {
        long base = firstMessageTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        SimulationSessionEntity session = new SimulationSessionEntity();
        session.setSessionId(sessionId);
        session.setTheme(theme);
        session.setPersonality(personality);
        session.setCreatedAt(base);
        session.setLastActivity(base + (messages.size() - 1) * 90_000L);
        session.setMessageCount(messages.size());
        sessionRepository.save(session);

        List<ChatMessageEntity> saved = new ArrayList<>();
        int index = 0;
        for (String[] m : messages) {
            ChatMessageEntity msg = new ChatMessageEntity();
            msg.setSessionId(sessionId);
            msg.setRole(m[0]);
            msg.setAvatar("self".equals(m[0]) ? Avatars.selfAvatar() : Avatars.otherAvatar(personality));
            msg.setContent(m[1]);
            msg.setOrderIndex(index);
            msg.setTimestamp(base + index * 90_000L);
            saved.add(messageRepository.save(msg));
            index++;
        }

        // 用真实评分逻辑（规则打分）生成分数、子技能分与评语
        scoringService.scoreSession(session);

        // 评分链路会把时间刷成“现在”，这里改回种子时间，保证社交记录按历史顺序展示
        session.setCreatedAt(base);
        session.setLastActivity(base + (messages.size() - 1) * 90_000L);
        session.setScoredAt(base + (messages.size() - 1) * 90_000L + 60_000L);
        sessionRepository.save(session);
        return session;
    }

    private void seedPlan() {
        List<SimulationSessionEntity> all = sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc();
        // 刷新画像（按修正后的评分时间重算 streak / 徽章 / 评语）
        profileService.refreshAll();
        Map<String, Object> plan = planService.generatePlan("auto", all);
        planService.writeDoc(PlanService.DOC_PLAN, plan);
        try {
            planService.generateReport(null);
        } catch (RuntimeException e) {
            log.debug("周报种子数据跳过：{}", e.getMessage());
        }
    }
}
