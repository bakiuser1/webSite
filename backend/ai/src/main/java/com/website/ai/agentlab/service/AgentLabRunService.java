package com.website.ai.agentlab.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.website.ai.agentlab.dto.AgentLabEventVO;
import com.website.ai.agentlab.dto.AgentLabRunRequest;
import com.website.ai.agentlab.dto.AgentLabRunVO;
import com.website.ai.agentlab.entity.AgentLabEvent;
import com.website.ai.agentlab.entity.AgentLabRun;
import com.website.ai.agentlab.repository.AgentLabEventRepository;
import com.website.ai.agentlab.repository.AgentLabRunRepository;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.core.task.TaskExecutor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** Agent Lab 运行控制器。P1 先支持服务端 dry-run，后续由工作流执行器替换节点模拟。 */
@Service
public class AgentLabRunService {

    private static final List<String> DRY_RUN_NODES = List.of(
            "goal", "classify", "memory", "retrieval", "plan", "tools", "reflect", "answer");

    private final AgentLabRunRepository runRepository;
    private final AgentLabEventRepository eventRepository;
    private final ObjectMapper objectMapper;
    private final TaskExecutor taskExecutor;
    private final Map<Long, CopyOnWriteArrayList<Consumer<AgentLabEventVO>>> subscribers = new ConcurrentHashMap<>();

    public AgentLabRunService(AgentLabRunRepository runRepository,
                              AgentLabEventRepository eventRepository,
                              ObjectMapper objectMapper,
                              TaskExecutor taskExecutor) {
        this.runRepository = runRepository;
        this.eventRepository = eventRepository;
        this.objectMapper = objectMapper;
        this.taskExecutor = taskExecutor;
    }

    public AgentLabRunVO create(Long userId, AgentLabRunRequest request) {
        String mode = request.normalizedMode();
        if (!mode.equals("dry-run")) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "当前阶段只支持 dry-run，真实模型运行将在 P2 接入");
        }

        AgentLabRun run = new AgentLabRun();
        run.setUserId(userId);
        run.setLessonId(request.lessonId().trim());
        run.setGoal(request.goal().trim());
        run.setMode(mode);
        run.setModelConfigId(request.modelConfigId());
        run.setStatus(AgentLabRun.CREATED);
        run.setCancelRequested(false);
        AgentLabRun saved = runRepository.save(run);
        taskExecutor.execute(() -> executeAsync(saved.getId(), userId));
        return AgentLabRunVO.from(saved);
    }

    @Transactional(readOnly = true)
    public AgentLabRunVO get(Long userId, Long runId) {
        return AgentLabRunVO.from(requireOwned(userId, runId));
    }

    @Transactional(readOnly = true)
    public List<AgentLabRunVO> history(Long userId) {
        return runRepository.findTop30ByUserIdOrderByCreatedAtDesc(userId).stream().map(AgentLabRunVO::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AgentLabEventVO> events(Long userId, Long runId, long afterSequence) {
        requireOwned(userId, runId);
        return eventRepository.findByRunIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(runId, afterSequence)
                .stream().map(AgentLabEventVO::from).toList();
    }

    @Transactional
    public AgentLabRunVO cancel(Long userId, Long runId) {
        AgentLabRun run = requireOwned(userId, runId);
        if (isTerminal(run.getStatus())) {
            return AgentLabRunVO.from(run);
        }
        run.setCancelRequested(true);
        run.setStatus(AgentLabRun.CANCEL_REQUESTED);
        return AgentLabRunVO.from(runRepository.save(run));
    }

    public void subscribe(Long userId, Long runId, Consumer<AgentLabEventVO> subscriber) {
        requireOwned(userId, runId);
        subscribers.computeIfAbsent(runId, ignored -> new CopyOnWriteArrayList<>()).add(subscriber);
    }

    public void unsubscribe(Long runId, Consumer<AgentLabEventVO> subscriber) {
        CopyOnWriteArrayList<Consumer<AgentLabEventVO>> list = subscribers.get(runId);
        if (list != null) {
            list.remove(subscriber);
            if (list.isEmpty()) {
                subscribers.remove(runId, list);
            }
        }
    }

    public void executeAsync(Long runId, Long userId) {
        AgentLabRun run = runRepository.findByIdAndUserId(runId, userId).orElse(null);
        if (run == null) {
            return;
        }

        try {
            run.setStatus(AgentLabRun.RUNNING);
            run.setStartedAt(LocalDateTime.now());
            runRepository.save(run);
            publish(run, "run.started", null, AgentLabRun.RUNNING,
                    Map.of("mode", run.getMode(), "lessonId", run.getLessonId()));

            for (String nodeId : DRY_RUN_NODES) {
                run = runRepository.findByIdAndUserId(runId, userId).orElseThrow();
                if (run.isCancelRequested()) {
                    finish(run, AgentLabRun.CANCELLED, "run.cancelled", Map.of("reason", "用户请求取消"));
                    return;
                }
                publish(run, "node.started", nodeId, "RUNNING", Map.of("source", "server-dry-run"));
                Thread.sleep(120);
                publish(run, "node.completed", nodeId, "SUCCEEDED", Map.of(
                        "inputSummary", "由上游节点传入的教学样例上下文",
                        "outputSummary", "节点完成，等待真实 Spring AI executor 接入",
                        "simulated", true));
            }
            finish(run, AgentLabRun.SUCCEEDED, "run.completed", Map.of("simulated", true));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            finish(run, AgentLabRun.CANCELLED, "run.cancelled", Map.of("reason", "执行线程被中断"));
        } catch (Exception e) {
            finish(run, AgentLabRun.FAILED, "run.failed", Map.of("message", safeMessage(e)));
        } finally {
            subscribers.remove(runId);
        }
    }

    private void finish(AgentLabRun run, String status, String eventType, Map<String, Object> payload) {
        run.setStatus(status);
        run.setCompletedAt(LocalDateTime.now());
        runRepository.save(run);
        publish(run, eventType, null, status, payload);
    }

    @Transactional
    protected void publish(AgentLabRun run, String eventType, String nodeId, String status, Map<String, Object> payload) {
        AgentLabEvent event = new AgentLabEvent();
        event.setRunId(run.getId());
        event.setSequenceNumber(eventRepository.countByRunId(run.getId()) + 1);
        event.setEventType(eventType);
        event.setNodeId(nodeId);
        event.setStatus(status);
        event.setPayload(toJson(payload));
        AgentLabEventVO saved = AgentLabEventVO.from(eventRepository.save(event));
        subscribers.getOrDefault(run.getId(), new CopyOnWriteArrayList<>()).forEach(subscriber -> subscriber.accept(saved));
    }

    private AgentLabRun requireOwned(Long userId, Long runId) {
        return runRepository.findByIdAndUserId(runId, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
    }

    private boolean isTerminal(String status) {
        return AgentLabRun.SUCCEEDED.equals(status) || AgentLabRun.FAILED.equals(status)
                || AgentLabRun.CANCELLED.equals(status) || AgentLabRun.TIMED_OUT.equals(status);
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    private String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message.substring(0, Math.min(message.length(), 500));
    }
}
