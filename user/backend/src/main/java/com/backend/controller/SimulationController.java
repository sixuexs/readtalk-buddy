package com.backend.controller;

import com.backend.model.ApiResponse;
import com.backend.model.dto.HistoryResponse;
import com.backend.model.dto.ScenarioDto;
import com.backend.model.dto.SendMessageRequest;
import com.backend.model.dto.SendMessageResponse;
import com.backend.model.dto.SessionSummaryDto;
import com.backend.model.dto.SimulationConfigDto;
import com.backend.model.dto.StartSimulationRequest;
import com.backend.model.dto.StartSimulationResponse;
import com.backend.service.SimulationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

// 情景模拟接口：字段与前端 api/simulation.ts 完全对齐
@RestController
@RequestMapping("/api/simulation")
public class SimulationController {

    private final SimulationService simulationService;

    public SimulationController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    /** 可选主题 / 性格列表 */
    @GetMapping("/config")
    public ApiResponse<SimulationConfigDto> config() {
        return ApiResponse.ok(simulationService.config());
    }

    /** 开局：返回 sessionId + 开场白 */
    @PostMapping("/start")
    public ApiResponse<StartSimulationResponse> start(@RequestBody(required = false) StartSimulationRequest request) {
        return ApiResponse.ok(simulationService.start(request));
    }

    /** 发送消息：返回对方回复；达到阈值时一并返回评分结果 */
    @PostMapping("/send")
    public ApiResponse<SendMessageResponse> send(@RequestBody(required = false) SendMessageRequest request) {
        return ApiResponse.ok(simulationService.send(request));
    }

    /** 会话历史 */
    @GetMapping("/history")
    public ApiResponse<HistoryResponse> history(@RequestParam(required = false) String sessionId) {
        return ApiResponse.ok(simulationService.history(sessionId));
    }

    /** 场景信息（scenarioId 传会话 id 或主题名均可） */
    @GetMapping("/scenario")
    public ApiResponse<ScenarioDto> scenario(@RequestParam(required = false) String scenarioId) {
        return ApiResponse.ok(simulationService.scenario(scenarioId));
    }

    /** 会话摘要列表（社交记录页 / 个人中心统计） */
    @GetMapping("/sessions")
    public ApiResponse<List<SessionSummaryDto>> sessions() {
        return ApiResponse.ok(simulationService.sessions());
    }

    /** 手动评分（自动评分之外的补充入口，便于演示与调试）：POST /api/simulation/score?sessionId=xxx */
    @PostMapping("/score")
    public ApiResponse<Map<String, Object>> score(@RequestParam(required = false) String sessionId) {
        return ApiResponse.ok(simulationService.score(sessionId));
    }

    /** 同上，路径传参写法：POST /api/simulation/score/{sessionId} */
    @PostMapping("/score/{sessionId}")
    public ApiResponse<Map<String, Object>> scoreByPath(@PathVariable String sessionId) {
        return ApiResponse.ok(simulationService.score(sessionId));
    }
}
