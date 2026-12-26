package com.website.ai.agentlab.controller;

import com.website.ai.agentlab.dto.AgentLabEventVO;
import com.website.ai.agentlab.dto.AgentLabLessonVO;
import com.website.ai.agentlab.dto.AgentLabRunRequest;
import com.website.ai.agentlab.dto.AgentLabRunVO;
import com.website.ai.agentlab.dto.AgentLabExerciseRequest;
import com.website.ai.agentlab.dto.AgentLabProgressVO;
import com.website.ai.agentlab.service.AgentLabCatalogService;
import com.website.ai.agentlab.service.AgentLabRunService;
import com.website.ai.agentlab.service.AgentLabProgressService;
import com.website.common.exception.BizException;
import com.website.common.result.Result;
import com.website.common.result.ResultCode;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

@RestController
@RequestMapping("/api/v1/ai/agent-lab")
public class AgentLabController {

    private final AgentLabCatalogService catalogService;
    private final AgentLabRunService runService;
    private final AgentLabProgressService progressService;

    public AgentLabController(AgentLabCatalogService catalogService, AgentLabRunService runService,
                              AgentLabProgressService progressService) {
        this.catalogService = catalogService;
        this.runService = runService;
        this.progressService = progressService;
    }

    @GetMapping("/catalog")
    public Result<List<AgentLabLessonVO>> catalog() {
        return Result.ok(catalogService.listLessons());
    }

    @GetMapping("/progress")
    public Result<List<AgentLabProgressVO>> progress(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return Result.ok(progressService.list(requireUser(userId)));
    }

    @PostMapping("/lessons/{lessonId}/submit")
    public Result<AgentLabProgressVO> submit(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                             @PathVariable String lessonId,
                                             @Valid @RequestBody AgentLabExerciseRequest request) {
        return Result.ok(progressService.submit(requireUser(userId), lessonId, request));
    }

    @PostMapping("/runs")
    public Result<AgentLabRunVO> createRun(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                           @Valid @RequestBody AgentLabRunRequest request) {
        return Result.ok(runService.create(requireUser(userId), request));
    }

    @GetMapping("/runs/history")
    public Result<List<AgentLabRunVO>> history(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return Result.ok(runService.history(requireUser(userId)));
    }

    @GetMapping("/runs/{id}")
    public Result<AgentLabRunVO> getRun(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                        @PathVariable("id") Long id) {
        return Result.ok(runService.get(requireUser(userId), id));
    }

    @GetMapping("/runs/{id}/events")
    public Result<List<AgentLabEventVO>> events(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                @PathVariable("id") Long id,
                                                @RequestParam(defaultValue = "0") long after) {
        return Result.ok(runService.events(requireUser(userId), id, Math.max(0, after)));
    }

    @GetMapping(value = "/runs/{id}/events/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                             @PathVariable("id") Long id,
                             @RequestParam(defaultValue = "0") long after) {
        Long uid = requireUser(userId);
        SseEmitter emitter = new SseEmitter(0L);
        AtomicLong lastSentSequence = new AtomicLong(Math.max(0, after));
        Consumer<AgentLabEventVO> subscriber = event -> {
            if (event.sequence() > lastSentSequence.get()) {
                lastSentSequence.set(event.sequence());
                send(emitter, event);
            }
        };
        emitter.onCompletion(() -> runService.unsubscribe(id, subscriber));
        emitter.onTimeout(() -> runService.unsubscribe(id, subscriber));
        emitter.onError(error -> runService.unsubscribe(id, subscriber));

        try {
            AgentLabRunVO run = runService.get(uid, id);
            if (isTerminal(run.status())) {
                for (AgentLabEventVO event : runService.events(uid, id, after)) {
                    subscriber.accept(event);
                }
                emitter.complete();
                return emitter;
            }
            runService.subscribe(uid, id, subscriber);
            for (AgentLabEventVO event : runService.events(uid, id, after)) {
                subscriber.accept(event);
            }
            emitter.send(SseEmitter.event().name("connected").data("{}"));
        } catch (IOException e) {
            emitter.completeWithError(e);
        }
        return emitter;
    }

    @PostMapping("/runs/{id}/cancel")
    public Result<AgentLabRunVO> cancel(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                        @PathVariable("id") Long id) {
        return Result.ok(runService.cancel(requireUser(userId), id));
    }

    private void send(SseEmitter emitter, AgentLabEventVO event) {
        try {
            emitter.send(SseEmitter.event()
                    .id(String.valueOf(event.sequence()))
                    .name(event.type())
                    .data(event));
        } catch (IOException e) {
            emitter.completeWithError(e);
        }
    }

    private boolean isTerminal(String status) {
        return "SUCCEEDED".equals(status) || "FAILED".equals(status)
                || "CANCELLED".equals(status) || "TIMED_OUT".equals(status);
    }

    private Long requireUser(Long userId) {
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }
}
