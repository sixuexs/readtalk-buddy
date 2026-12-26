package com.backend.controller;

import com.backend.model.ApiResponse;
import com.backend.model.dto.RelationCoachRequest;
import com.backend.service.RelationCoachService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// 关系维护顾问：图谱页「如何主动维护？立即查看」弹出窗口背后的接口
@RestController
@RequestMapping("/api/coach/relation")
public class RelationCoachController {

    private static final Logger log = LoggerFactory.getLogger(RelationCoachController.class);
    /** SSE 连接最长保留 2 分钟，超时前端会走本地兜底 */
    private static final long SSE_TIMEOUT_MS = 120_000L;

    private final RelationCoachService relationCoachService;
    private final ObjectMapper objectMapper;
    // 演示系统并发很小，单线程足够，避免请求堆积时把 Tomcat 线程占满
    private final ExecutorService streamPool = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "coach-sse");
        thread.setDaemon(true);
        return thread;
    });

    public RelationCoachController(RelationCoachService relationCoachService, ObjectMapper objectMapper) {
        this.relationCoachService = relationCoachService;
        this.objectMapper = objectMapper;
    }

    /** 首次打开弹窗：生成现状判断 + 3 条建议 + 开场话术 */
    @PostMapping("/advice")
    public ApiResponse<Map<String, Object>> advice(@RequestBody RelationCoachRequest request) {
        return ApiResponse.ok(relationCoachService.advice(request));
    }

    /** 流式版：边生成边推送，前端无需等整段生成完 */
    @PostMapping(value = "/advice/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter adviceStream(@RequestBody RelationCoachRequest request) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emitter.onTimeout(emitter::complete);
        streamPool.submit(() -> {
            try {
                relationCoachService.streamAdvice(request, (event, data) -> {
                    try {
                        emitter.send(SseEmitter.event()
                                .name(event)
                                .data(objectMapper.writeValueAsString(data), MediaType.TEXT_PLAIN));
                    } catch (Exception sendError) {
                        throw new IllegalStateException("SSE 推送失败：" + sendError.getMessage(), sendError);
                    }
                });
                emitter.complete();
            } catch (Exception e) {
                log.warn("顾问流式接口中断：{}", e.getMessage());
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    /** 弹窗内追问：带联系人档案与上下文继续对话 */
    @PostMapping("/ask")
    public ApiResponse<Map<String, Object>> ask(@RequestBody RelationCoachRequest request) {
        return ApiResponse.ok(relationCoachService.ask(request));
    }
}
