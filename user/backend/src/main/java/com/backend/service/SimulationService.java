package com.backend.service;

import com.backend.client.LlmClient;
import com.backend.entity.ChatMessageEntity;
import com.backend.entity.ContactEntity;
import com.backend.entity.SimulationSessionEntity;
import com.backend.model.ApiException;
import com.backend.model.dto.ChatMessageDto;
import com.backend.model.dto.HistoryResponse;
import com.backend.model.dto.ScenarioDto;
import com.backend.model.dto.SendMessageRequest;
import com.backend.model.dto.SendMessageResponse;
import com.backend.model.dto.SessionSummaryDto;
import com.backend.model.dto.SimulationConfigDto;
import com.backend.model.dto.StartSimulationRequest;
import com.backend.model.dto.StartSimulationResponse;
import com.backend.repository.ChatMessageRepository;
import com.backend.repository.ContactRepository;
import com.backend.repository.SimulationSessionRepository;
import com.backend.util.Avatars;
import com.backend.util.Params;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 情景模拟会话编排：配置 → 开局 → 多轮对话 → 历史 → 摘要列表 → 自动评分
@Service
public class SimulationService {

    private static final Logger log = LoggerFactory.getLogger(SimulationService.class);
    private static final int MAX_MESSAGE_LENGTH = 500;
    private static final String SELF = "self";
    private static final String OTHER = "other";

    private final SimulationSessionRepository sessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ContactRepository contactRepository;
    private final LlmClient llmClient;
    private final PromptBuilder promptBuilder;
    private final ScoringService scoringService;
    private final ProfileService profileService;

    @Value("${app.simulation.auto-score-after:3}")
    private int autoScoreAfter;

    @Value("${app.simulation.history-window:12}")
    private int historyWindow;

    public SimulationService(SimulationSessionRepository sessionRepository,
                             ChatMessageRepository chatMessageRepository,
                             ContactRepository contactRepository,
                             LlmClient llmClient,
                             PromptBuilder promptBuilder,
                             ScoringService scoringService,
                             ProfileService profileService) {
        this.sessionRepository = sessionRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.contactRepository = contactRepository;
        this.llmClient = llmClient;
        this.promptBuilder = promptBuilder;
        this.scoringService = scoringService;
        this.profileService = profileService;
    }

    // ──────────────────────── 配置 ────────────────────────

    public SimulationConfigDto config() {
        return new SimulationConfigDto(new ArrayList<>(SubSkillConstants.THEMES),
                new ArrayList<>(SubSkillConstants.PERSONALITIES));
    }

    /** 当前回复模式（siliconflow / modelscope / local），供状态接口与前端提示 */
    public String mode() {
        return llmClient.providerName().equals("local") || !llmClient.isEnabled()
                ? "local" : llmClient.providerName();
    }

    public String model() {
        return llmClient.activeModel();
    }

    // ──────────────────────── 开局 ────────────────────────

    @Transactional
    public StartSimulationResponse start(StartSimulationRequest request) {
        if (request == null) {
            throw new ApiException(400, "请求体不能为空");
        }
        String theme = trimTo(request.getTheme());
        String personality = trimTo(request.getPersonality());

        ContactEntity contact = null;
        if (Params.notBlank(request.getRelatedContactId())) {
            contact = contactRepository.findById(request.getRelatedContactId().trim()).orElse(null);
            if (personality.isEmpty() && contact != null && Params.notBlank(contact.getPersonality())) {
                personality = contact.getPersonality().trim();
            }
        }
        if (theme.isEmpty()) {
            throw new ApiException(400, "请先选择一个对话主题");
        }
        if (personality.isEmpty()) {
            throw new ApiException(400, "请先选择对方的性格");
        }
        if (theme.length() > 40 || personality.length() > 40) {
            throw new ApiException(400, "主题和性格最多 40 个字");
        }

        String sessionId = "sim-" + Params.shortUuid();
        String focusSubSkill = null;
        if (Params.notBlank(request.getFocusSubSkill())) {
            focusSubSkill = request.getFocusSubSkill().trim();
            if (!SubSkillConstants.isValidSubSkill(focusSubSkill)) {
                throw new ApiException(400, "未知的专项练习子技能：" + focusSubSkill);
            }
        }

        SimulationSessionEntity session = new SimulationSessionEntity();
        session.setSessionId(sessionId);
        session.setTheme(theme);
        session.setPersonality(personality);
        session.setRelatedContactId(contact == null ? null : contact.getId());
        session.setFocusSubSkill(focusSubSkill);
        Integer baseline = focusSubSkill == null ? null : profileService.subSkillAverage(focusSubSkill);
        session.setFocusBaseline(baseline == null ? null : baseline.doubleValue());
        session.setPrescriptionTaskId(Params.strOrNull(request.getPrescriptionTaskId()));
        session.setSelfState(Params.strOrNull(request.getSelfState()));
        long now = System.currentTimeMillis();
        session.setCreatedAt(now);
        session.setLastActivity(now);
        session.setMessageCount(0);
        sessionRepository.save(session);

        String name = promptBuilder.personaName(personality);
        String systemPrompt = promptBuilder.systemPrompt(theme, personality, focusSubSkill, name);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("personaName", name);
        meta.put("scene", promptBuilder.sceneDescription(theme));

        String greeting;
        boolean degraded = false;
        if (llmClient.isEnabled()) {
            try {
                List<LlmClient.LlmMessage> messages = new ArrayList<>();
                messages.add(new LlmClient.LlmMessage("system", systemPrompt));
                messages.add(new LlmClient.LlmMessage("user", promptBuilder.greetingInstruction(session)));
                greeting = LlmClient.cleanReply(llmClient.chat(messages));
                if (greeting.isBlank()) {
                    throw new ApiException(502, "开场白为空");
                }
            } catch (RuntimeException e) {
                log.warn("开场白生成失败，降级本地模板：[{}] {}", e.getClass().getSimpleName(), e.getMessage());
                greeting = promptBuilder.greetingFallback(theme, personality, sessionId);
                degraded = true;
            }
        } else {
            greeting = promptBuilder.greetingFallback(theme, personality, sessionId);
            degraded = true;
        }

        long ts = System.currentTimeMillis();
        ChatMessageEntity other = saveMessage(sessionId, OTHER, Avatars.otherAvatar(personality), greeting, 0, ts);
        session.setMessageCount(1);
        session.setLastActivity(ts);
        sessionRepository.save(session);

        meta.put("llmDegraded", degraded);
        meta.put("llmMode", llmClient.modeDescription());

        return new StartSimulationResponse(
                sessionId,
                toDto(other),
                mode(),
                model(),
                focusSubSkill,
                session.getFocusBaseline(),
                meta
        );
    }

    // ──────────────────────── 发送消息 ────────────────────────

    @Transactional
    public SendMessageResponse send(SendMessageRequest request) {
        if (request == null) {
            throw new ApiException(400, "请求体不能为空");
        }
        String sessionId = request.resolveSessionId();
        if (Params.isBlank(sessionId)) {
            throw new ApiException(400, "缺少会话 id（scenarioId / sessionId）");
        }
        String text = trimTo(request.getMessage());
        if (text.isEmpty()) {
            throw new ApiException(400, "消息内容不能为空");
        }
        if (text.length() > MAX_MESSAGE_LENGTH) {
            throw new ApiException(400, "单条消息最多 " + MAX_MESSAGE_LENGTH + " 字");
        }

        SimulationSessionEntity session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ApiException(404, "会话不存在或已被重置，请重新开始一场模拟"));

        List<ChatMessageEntity> history = chatMessageRepository.findBySessionIdOrderByOrderIndexAsc(sessionId);
        int nextIndex = history.isEmpty() ? 0 : history.get(history.size() - 1).getOrderIndex() + 1;

        long ts = System.currentTimeMillis();
        ChatMessageEntity selfMsg = saveMessage(sessionId, SELF, Avatars.selfAvatar(), text, nextIndex, ts);
        history.add(selfMsg);

        String name = promptBuilder.personaName(session.getPersonality());
        String systemPrompt = promptBuilder.systemPrompt(session.getTheme(), session.getPersonality(),
                session.getFocusSubSkill(), name);

        String reply;
        boolean degraded = false;
        if (llmClient.isEnabled()) {
            try {
                List<LlmClient.LlmMessage> messages = promptBuilder.conversation(systemPrompt, history, historyWindow);
                reply = LlmClient.cleanReply(llmClient.chat(messages));
                if (reply.isBlank()) {
                    throw new ApiException(502, "模型回复为空");
                }
            } catch (RuntimeException e) {
                log.warn("对话回复生成失败，降级本地模板：[{}] {}", e.getClass().getSimpleName(), e.getMessage());
                reply = promptBuilder.replyFallback(session.getTheme(), session.getPersonality(), text,
                        history.size() / 2);
                degraded = true;
            }
        } else {
            reply = promptBuilder.replyFallback(session.getTheme(), session.getPersonality(), text,
                    history.size() / 2);
            degraded = true;
        }

        long replyTs = System.currentTimeMillis();
        ChatMessageEntity otherMsg = saveMessage(sessionId, OTHER, Avatars.otherAvatar(session.getPersonality()),
                reply, nextIndex + 1, replyTs);

        int userMessageCount = (int) history.stream().filter(m -> SELF.equals(m.getRole())).count();
        session.setMessageCount(nextIndex + 2);
        session.setLastActivity(replyTs);

        boolean scoredNow = false;
        Map<String, Object> scoreResult = null;
        if (session.getScore() == null && autoScoreAfter > 0 && userMessageCount >= autoScoreAfter) {
            ScoringService.Result result = scoringService.scoreSession(session);
            scoredNow = true;
            scoreResult = result.toApiMap();
        } else {
            sessionRepository.save(session);
        }

        return new SendMessageResponse(
                sessionId,
                toDto(otherMsg),
                scoredNow,
                scoreResult,
                userMessageCount,
                Math.max(0, autoScoreAfter)
        );
    }

    // ──────────────────────── 历史 / 场景 / 列表 ────────────────────────

    @Transactional(readOnly = true)
    public HistoryResponse history(String sessionId) {
        String id = trimTo(sessionId);
        if (id.isEmpty()) {
            throw new ApiException(400, "缺少 sessionId");
        }
        SimulationSessionEntity session = sessionRepository.findById(id)
                .orElseThrow(() -> new ApiException(404, "会话不存在或已被重置"));
        List<ChatMessageEntity> list = chatMessageRepository.findBySessionIdOrderByOrderIndexAsc(id);
        List<ChatMessageDto> messages = list.stream().map(this::toDto).toList();
        return new HistoryResponse(id, messages, session.getTheme(), session.getPersonality(),
                session.getScore(), session.getScore() != null);
    }

    @Transactional(readOnly = true)
    public ScenarioDto scenario(String scenarioId) {
        String id = trimTo(scenarioId);
        if (id.isEmpty()) {
            throw new ApiException(400, "缺少 scenarioId");
        }
        SimulationSessionEntity session = sessionRepository.findById(id).orElse(null);
        String theme = session != null ? session.getTheme() : (SubSkillConstants.THEMES.contains(id) ? id : "读书交流");
        String personality = session != null ? session.getPersonality() : "";
        return new ScenarioDto(id, promptBuilder.scenarioTitle(theme), promptBuilder.sceneDescription(theme),
                theme, personality);
    }

    @Transactional(readOnly = true)
    public List<SessionSummaryDto> sessions() {
        List<SimulationSessionEntity> list = sessionRepository.findAllByOrderByLastActivityDesc();
        List<SessionSummaryDto> result = new ArrayList<>();
        for (SimulationSessionEntity s : list) {
            int messageCount = s.getMessageCount() == null ? 0 : s.getMessageCount();
            if (messageCount == 0) {
                messageCount = (int) chatMessageRepository.findBySessionIdOrderByOrderIndexAsc(s.getSessionId())
                        .stream().filter(m -> Params.notBlank(m.getContent())).count();
            }
            result.add(new SessionSummaryDto(s.getSessionId(), s.getTheme(), s.getPersonality(), s.getScore(),
                    messageCount, s.getLastActivity(), s.getCreatedAt(), s.getScoredAt(), s.getFocusSubSkill()));
        }
        return result;
    }

    // ──────────────────────── 手动评分 ────────────────────────

    @Transactional
    public Map<String, Object> score(String sessionId) {
        String id = trimTo(sessionId);
        if (id.isEmpty()) {
            throw new ApiException(400, "缺少 sessionId");
        }
        SimulationSessionEntity session = sessionRepository.findById(id)
                .orElseThrow(() -> new ApiException(404, "会话不存在或已被重置"));
        ScoringService.Result result = scoringService.scoreSession(session);
        Map<String, Object> map = result.toApiMap();
        map.put("sessionId", id);
        map.put("theme", session.getTheme());
        map.put("personality", session.getPersonality());
        return map;
    }

    /** 会话详情（含评语），供内部与演示状态接口使用 */
    @Transactional(readOnly = true)
    public Map<String, Object> detail(String sessionId) {
        SimulationSessionEntity session = sessionRepository.findById(trimTo(sessionId))
                .orElseThrow(() -> new ApiException(404, "会话不存在"));
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("sessionId", session.getSessionId());
        map.put("theme", session.getTheme());
        map.put("personality", session.getPersonality());
        map.put("score", session.getScore());
        map.put("scoredAt", session.getScoredAt());
        map.put("messageCount", session.getMessageCount());
        map.put("focusSubSkill", session.getFocusSubSkill());
        map.put("evaluation", session.getEvaluationJson());
        return map;
    }

    // ──────────────────────── 内部工具 ────────────────────────

    private ChatMessageEntity saveMessage(String sessionId, String role, String avatar, String content,
                                          int orderIndex, long timestamp) {
        ChatMessageEntity msg = new ChatMessageEntity();
        msg.setSessionId(sessionId);
        msg.setRole(role);
        msg.setAvatar(avatar);
        msg.setContent(content);
        msg.setOrderIndex(orderIndex);
        msg.setTimestamp(timestamp);
        return chatMessageRepository.save(msg);
    }

    private ChatMessageDto toDto(ChatMessageEntity m) {
        return new ChatMessageDto(String.valueOf(m.getId()), m.getRole(), m.getAvatar(), m.getContent(),
                m.getTimestamp());
    }

    private String trimTo(String s) {
        return s == null ? "" : s.trim();
    }
}
