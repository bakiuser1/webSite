package com.website.ai.agentlab.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.website.ai.agentlab.dto.AgentLabEventVO;
import com.website.ai.agentlab.dto.AgentLabRunRequest;
import com.website.ai.agentlab.dto.AgentLabRunVO;
import com.website.ai.agentlab.entity.AgentLabEvent;
import com.website.ai.agentlab.entity.AgentLabRun;
import com.website.ai.agentlab.model.RouteDecision;
import com.website.ai.agentlab.model.EvaluationResult;
import com.website.ai.agentlab.model.ExecutionPlan;
import com.website.ai.agentlab.repository.AgentLabEventRepository;
import com.website.ai.agentlab.repository.AgentLabRunRepository;
import com.website.ai.dto.ModelCredential;
import com.website.ai.service.ModelConfigService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.document.Document;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.core.task.TaskExecutor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** Agent Lab 运行控制器。P1 先支持服务端 dry-run，后续由工作流执行器替换节点模拟。 */
@Service
public class AgentLabRunService {

    private static final List<String> DRY_RUN_NODES = List.of(
            "goal", "classify", "memory", "retrieval", "plan", "auth", "tools", "reflect", "answer");

    private final AgentLabRunRepository runRepository;
    private final AgentLabEventRepository eventRepository;
    private final ObjectMapper objectMapper;
    private final TaskExecutor taskExecutor;
    private final ModelConfigService modelConfigService;
    private final AgentChatClientFactory agentChatClientFactory;
    private final AgentRagService agentRagService;
    private final AgentToolExecutionService agentToolExecutionService;
    private final AgentReflectionService agentReflectionService;
    private final AgentAnswerService agentAnswerService;
    private final Map<Long, CopyOnWriteArrayList<Consumer<AgentLabEventVO>>> subscribers = new ConcurrentHashMap<>();
    private final Map<Long, Object> eventLocks = new ConcurrentHashMap<>();

    public AgentLabRunService(AgentLabRunRepository runRepository,
                              AgentLabEventRepository eventRepository,
                              ObjectMapper objectMapper,
                              TaskExecutor taskExecutor,
                              ModelConfigService modelConfigService,
                              AgentChatClientFactory agentChatClientFactory,
                              AgentRagService agentRagService,
                              AgentToolExecutionService agentToolExecutionService,
                              AgentReflectionService agentReflectionService,
                              AgentAnswerService agentAnswerService) {
        this.runRepository = runRepository;
        this.eventRepository = eventRepository;
        this.objectMapper = objectMapper;
        this.taskExecutor = taskExecutor;
        this.modelConfigService = modelConfigService;
        this.agentChatClientFactory = agentChatClientFactory;
        this.agentRagService = agentRagService;
        this.agentToolExecutionService = agentToolExecutionService;
        this.agentReflectionService = agentReflectionService;
        this.agentAnswerService = agentAnswerService;
    }

    public AgentLabRunVO create(Long userId, AgentLabRunRequest request) {
        String mode = request.normalizedMode();
        if (!mode.equals("dry-run") && !mode.equals("live-run")) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "实验模式只支持 dry-run 或 live-run");
        }
        if (mode.equals("live-run") && request.modelConfigId() == null) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "真实运行需要选择模型配置");
        }

        AgentLabRun run = new AgentLabRun();
        run.setUserId(userId);
        run.setLessonId(request.lessonId().trim());
        run.setGoal(request.goal().trim());
        run.setMode(mode);
        run.setModelConfigId(request.modelConfigId());
        run.setTemperature(request.temperature());
        run.setMaxTokens(request.maxTokens());
        run.setMaxIterations(request.maxIterations());
        run.setTimeoutSeconds(request.timeoutSeconds());
        run.setAuthEnabled(request.authEnabled() == null || request.authEnabled());
        run.setMemoryEnabled(request.memoryEnabled() == null || request.memoryEnabled());
        run.setRagEnabled(request.ragEnabled() == null || request.ragEnabled());
        run.setToolsEnabled(request.toolsEnabled() == null || request.toolsEnabled());
        run.setReflectionEnabled(request.reflectionEnabled() == null || request.reflectionEnabled());
        run.setStreamingEnabled(request.streamingEnabled() == null || request.streamingEnabled());
        run.setTopK(request.topK() == null ? 3 : request.topK());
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

            List<Document> retrieved = run.isRagEnabled() ? retrieveAndTrace(run) : List.of();
            if (!run.isRagEnabled()) {
                publish(run, "node.skipped", "retrieval", "SKIPPED", Map.of(
                        "enabled", false, "reason", "RAG 检索开关已关闭"));
            }
            RouteDecision route = null;
            String answer = "";
            if ("live-run".equals(run.getMode())) {
                route = executeLiveClassification(run, retrieved);
                publishMemoryEvent(run, route, "live-run");
                String retrievedContext = retrieved.stream().map(Document::getFormattedContent)
                        .reduce((left, right) -> left + "\n---\n" + right).orElse("无匹配教学文档");
                EvaluationResult evaluation = null;
                ExecutionPlan plan = null;
                for (int iteration = 1; iteration <= run.getMaxIterations(); iteration++) {
                run = runRepository.findByIdAndUserId(runId, userId).orElseThrow();
                if (run.isCancelRequested()) {
                    finish(run, AgentLabRun.CANCELLED, "run.cancelled", Map.of("reason", "用户请求取消"));
                    return;
                }
                if (isTimedOut(run)) {
                    finish(run, AgentLabRun.TIMED_OUT, "run.timed_out", Map.of(
                            "timeoutSeconds", run.getTimeoutSeconds(), "reason", "超过实验超时限制"));
                    return;
                }
                publish(run, "node.started", "plan", "RUNNING", Map.of("iteration", iteration,
                        "maxIterations", run.getMaxIterations(), "api", "ChatClient.call().responseEntity(ExecutionPlan.class)"));
                plan = executeLivePlan(run, route, retrievedContext, iteration);
                publish(run, "node.completed", "plan", "SUCCEEDED", Map.of("iteration", iteration,
                        "objective", plan.objective() == null ? "" : plan.objective(),
                        "steps", plan.steps() == null ? List.of() : plan.steps(),
                        "useTools", plan.useTools(),
                        "rationale", plan.rationale() == null ? "" : plan.rationale()));
                publishAuthorizationCheck(run, route, plan, iteration);
                AgentLabRun toolRun = run;
                String toolResult;
                if (!run.isToolsEnabled() || !run.isAuthEnabled() || !route.needsTools() || !plan.useTools()) {
                    String reason = !run.isToolsEnabled() ? "工具调用开关已关闭"
                            : !run.isAuthEnabled() ? "权限检查开关已关闭"
                            : !route.needsTools() ? "请求分类未请求工具" : "执行计划未请求工具";
                    publish(run, "node.skipped", "tools", "SKIPPED", Map.of(
                            "enabled", false, "reason", reason, "iteration", iteration));
                    toolResult = reason;
                } else {
                    publish(run, "node.started", "tools", "RUNNING", Map.of(
                            "api", "ToolCallback.call(arguments)",
                            "iteration", iteration,
                            "components", List.of("@Tool", "MethodToolCallbackProvider", "ToolCallback", "PermissionWhitelist")));
                    toolResult = agentToolExecutionService.execute(toolRun, route, true,
                            (eventType, payload) -> publish(toolRun, eventType,
                            "tools", eventType.endsWith("failed") || eventType.endsWith("denied") ? "FAILED" : "SUCCEEDED", payload));
                    publish(run, "node.completed", "tools", "SUCCEEDED", Map.of(
                            "needsTools", route.needsTools(), "planUseTools", plan.useTools(),
                            "executed", route.needsTools() && plan.useTools(), "iteration", iteration));
                }
                publish(run, "node.started", "answer", "RUNNING", Map.of("api", "ChatClient.call().content()", "iteration", iteration));
                answer = agentAnswerService.answer(run, route, plan, retrievedContext, toolResult, iteration,
                        evaluation == null ? List.of() : evaluation.issues());
                publish(run, "node.completed", "answer", "SUCCEEDED", Map.of("iteration", iteration,
                        "answerLength", answer == null ? 0 : answer.length()));
                if (!run.isReflectionEnabled()) {
                    publish(run, "node.skipped", "reflect", "SKIPPED", Map.of(
                            "enabled", false, "reason", "反思开关已关闭", "iteration", iteration));
                    break;
                }
                publish(run, "node.started", "reflect", "RUNNING", Map.of(
                        "api", "ChatClient.call().responseEntity(EvaluationResult.class)",
                        "iteration", iteration, "components", List.of("ChatClient", "StructuredOutputConverter", "EvaluationResult", "maxIterations")));
                long reflectionStarted = System.currentTimeMillis();
                evaluation = agentReflectionService.evaluate(run, route, answer, plan, toolResult);
                publish(run, "reflection.completed", "reflect", "SUCCEEDED", Map.of(
                        "score", evaluation.score(),
                        "passed", evaluation.passed(),
                        "issues", evaluation.issues() == null ? List.of() : evaluation.issues(),
                        "shouldRetry", evaluation.shouldRetry(),
                        "durationMs", System.currentTimeMillis() - reflectionStarted,
                        "iteration", iteration,
                        "maxIterations", run.getMaxIterations()));
                publish(run, "node.completed", "reflect", "SUCCEEDED", Map.of(
                        "passed", evaluation.passed(), "shouldRetry", evaluation.shouldRetry(), "iteration", iteration));
                if (evaluation.passed() || !evaluation.shouldRetry() || iteration >= run.getMaxIterations()) {
                    break;
                }
                publish(run, "workflow.retry", null, "RETRYING", Map.of("nextIteration", iteration + 1,
                        "reason", "反思节点建议重试"));
                }
                if (answer != null && !answer.isBlank()) {
                    publish(run, "answer.ready", "answer", "SUCCEEDED", Map.of(
                            "answerLength", answer.length(), "answerPreview", summarize(answer, 1000)));
                }
            }
            for (String nodeId : DRY_RUN_NODES) {
                run = runRepository.findByIdAndUserId(runId, userId).orElseThrow();
                if (run.isCancelRequested()) {
                    finish(run, AgentLabRun.CANCELLED, "run.cancelled", Map.of("reason", "用户请求取消"));
                    return;
                }
                if (isTimedOut(run)) {
                    finish(run, AgentLabRun.TIMED_OUT, "run.timed_out", Map.of(
                            "timeoutSeconds", run.getTimeoutSeconds(), "reason", "超过实验超时限制"));
                    return;
                }
                if ("classify".equals(nodeId) || "retrieval".equals(nodeId)
                        || ("live-run".equals(run.getMode()) && Set.of("memory", "plan", "auth", "tools", "reflect", "answer").contains(nodeId))) {
                    continue;
                }
                if ("auth".equals(nodeId) && !run.isAuthEnabled()) {
                    publish(run, "node.skipped", nodeId, "SKIPPED", Map.of("enabled", false, "reason", "权限检查开关已关闭"));
                    continue;
                }
                if ("memory".equals(nodeId)) {
                    publishMemoryEvent(run, null, "dry-run");
                    continue;
                }
                if ("retrieval".equals(nodeId) && !run.isRagEnabled()) {
                    publish(run, "node.skipped", nodeId, "SKIPPED", Map.of(
                            "enabled", false, "reason", "RAG 检索开关已关闭"));
                    continue;
                }
                if ("tools".equals(nodeId) && !run.isToolsEnabled()) {
                    publish(run, "node.skipped", nodeId, "SKIPPED", Map.of(
                            "enabled", false, "reason", "工具调用开关已关闭"));
                    continue;
                }
                if ("reflect".equals(nodeId) && !run.isReflectionEnabled()) {
                    publish(run, "node.skipped", nodeId, "SKIPPED", Map.of(
                            "enabled", false, "reason", "反思开关已关闭"));
                    continue;
                }
                publish(run, "node.started", nodeId, "RUNNING", Map.of("source", "server-dry-run"));
                Thread.sleep(120);
                publish(run, "node.completed", nodeId, "SUCCEEDED", Map.of(
                        "inputSummary", "由上游节点传入的教学样例上下文",
                        "outputSummary", "节点完成，等待真实 Spring AI executor 接入",
                        "simulated", !"live-run".equals(run.getMode())));
            }
            finish(run, AgentLabRun.SUCCEEDED, "run.completed",
                    Map.of("simulated", !"live-run".equals(run.getMode()),
                            "answerPreview", "live-run".equals(run.getMode()) ? summarize(answer, 1000) : ""));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            finish(run, AgentLabRun.CANCELLED, "run.cancelled", Map.of("reason", "执行线程被中断"));
        } catch (Exception e) {
            finish(run, AgentLabRun.FAILED, "run.failed", Map.of("message", safeMessage(e)));
        } finally {
            subscribers.remove(runId);
            eventLocks.remove(runId);
        }
    }

    private List<Document> retrieveAndTrace(AgentLabRun run) {
        publish(run, "node.started", "retrieval", "RUNNING", Map.of(
                "api", "VectorStore.similaritySearch(SearchRequest)",
                "components", List.of("TokenTextSplitter", "TeachingEmbeddingModel", "SimpleVectorStore", "SearchRequest")));
        List<Document> retrieved = agentRagService.retrieve(run.getGoal(), run.getTopK());
        publish(run, "retrieval.completed", "retrieval", "SUCCEEDED", Map.of(
                "queryLength", run.getGoal().length(),
                "topK", run.getTopK(),
                "documentCount", retrieved.size(),
                "embeddingModel", "TeachingEmbeddingModel (deterministic teaching fallback)",
                "vectorStore", "SimpleVectorStore"));
        return retrieved;
    }

    private RouteDecision executeLiveClassification(AgentLabRun run, List<Document> retrieved) {
        long started = System.currentTimeMillis();
        publish(run, "node.started", "classify", "RUNNING", Map.of(
                "api", "ChatClient.call().entity(RouteDecision.class)",
                "components", List.of("ChatClient", "ChatModelCallAdvisor", "StructuredOutputConverter")));
        try {
            ModelCredential credential = modelConfigService.resolve(run.getUserId(), run.getModelConfigId());
            String conversationId = run.isMemoryEnabled() ? "agent-lab:" + run.getId() : null;
            String retrievedContext = retrieved.stream()
                    .map(Document::getFormattedContent)
                    .reduce((left, right) -> left + "\n---\n" + right)
                    .orElse("无匹配教学文档");
            if (run.isMemoryEnabled()) {
                publish(run, "advisor.started", "classify", "RUNNING", Map.of(
                        "advisor", "MessageChatMemoryAdvisor",
                        "conversationId", conversationId,
                        "memoryMessages", agentChatClientFactory.memoryMessageCount(conversationId)));
            }
            Map<String, Object> modelRequest = new java.util.LinkedHashMap<>();
            modelRequest.put("api", "ChatClient.call().responseEntity(RouteDecision.class)");
            modelRequest.put("model", credential.modelName());
            modelRequest.put("temperature", run.getTemperature());
            modelRequest.put("maxTokens", run.getMaxTokens());
            modelRequest.put("goalLength", run.getGoal().length());
            publish(run, "model.requested", "classify", "RUNNING", modelRequest);

            ChatClient chatClient = agentChatClientFactory.create(
                    credential, run.getTemperature(), run.getMaxTokens(), conversationId);
            ResponseEntity<ChatResponse, RouteDecision> responseEntity = chatClient.prompt()
                    .system("你是 Agent 请求分类器。根据用户目标和检索到的 Spring AI 教学上下文输出 JSON。"
                            + "taskType 只能是 knowledge、coding、research，riskLevel 只能是 low、medium、high。"
                            + "教学上下文：\n" + retrievedContext)
                    .user(run.getGoal())
                    .call()
                    .responseEntity(RouteDecision.class);
            RouteDecision route = responseEntity.entity();
            ChatResponse response = responseEntity.response();
            if (run.isMemoryEnabled()) {
                publish(run, "advisor.completed", "classify", "SUCCEEDED", Map.of(
                        "advisor", "MessageChatMemoryAdvisor",
                        "conversationId", conversationId,
                        "memoryMessages", agentChatClientFactory.memoryMessageCount(conversationId)));
            }
            Map<String, Object> modelResult = new java.util.LinkedHashMap<>();
            modelResult.put("model", credential.modelName());
            modelResult.put("durationMs", System.currentTimeMillis() - started);
            if (response != null && response.getMetadata() != null && response.getMetadata().getUsage() != null) {
                modelResult.put("promptTokens", response.getMetadata().getUsage().getPromptTokens());
                modelResult.put("completionTokens", response.getMetadata().getUsage().getCompletionTokens());
                modelResult.put("totalTokens", response.getMetadata().getUsage().getTotalTokens());
            }
            publish(run, "model.completed", "classify", "SUCCEEDED", modelResult);

            Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("taskType", route.taskType());
            result.put("riskLevel", route.riskLevel());
            result.put("needsRetrieval", route.needsRetrieval());
            result.put("needsTools", route.needsTools());
            result.put("durationMs", System.currentTimeMillis() - started);
            if (response != null && response.getMetadata() != null && response.getMetadata().getUsage() != null) {
                result.put("promptTokens", response.getMetadata().getUsage().getPromptTokens());
                result.put("completionTokens", response.getMetadata().getUsage().getCompletionTokens());
                result.put("totalTokens", response.getMetadata().getUsage().getTotalTokens());
            }
            publish(run, "node.completed", "classify", "SUCCEEDED", result);
            return route;
        } catch (Exception e) {
            Map<String, Object> failure = new java.util.LinkedHashMap<>();
            failure.put("message", safeMessage(e));
            failure.put("durationMs", System.currentTimeMillis() - started);
            publish(run, "model.failed", "classify", "FAILED", failure);
            publish(run, "node.failed", "classify", "FAILED", failure);
            throw e;
        }
    }

    private ExecutionPlan executeLivePlan(AgentLabRun run, RouteDecision route, String retrievedContext,
                                          int iteration) {
        ModelCredential credential = modelConfigService.resolve(run.getUserId(), run.getModelConfigId());
        String conversationId = run.isMemoryEnabled() ? "agent-lab:" + run.getId() + ":plan" : null;
        ChatClient chatClient = agentChatClientFactory.create(
                credential, run.getTemperature(), run.getMaxTokens(), conversationId);
        Map<String, Object> request = new java.util.LinkedHashMap<>();
        request.put("model", credential.modelName());
        request.put("temperature", run.getTemperature());
        request.put("maxTokens", run.getMaxTokens());
        request.put("iteration", iteration);
        publish(run, "model.requested", "plan", "RUNNING", request);
        long started = System.currentTimeMillis();
        try {
            ResponseEntity<ChatResponse, ExecutionPlan> responseEntity = chatClient.prompt()
                    .system("你是 Agent Lab 的计划节点。请根据用户目标、请求分类和检索上下文，" +
                            "只输出 JSON，字段为 objective、steps(string数组)、useTools(boolean)、rationale。" +
                            "steps 只描述本轮要做的执行步骤，不要编造已经完成的结果。")
                    .user("用户目标：" + run.getGoal()
                            + "\n请求分类：" + route
                            + "\n检索上下文：\n" + retrievedContext
                            + "\n当前迭代：" + iteration)
                    .call()
                    .responseEntity(ExecutionPlan.class);
            ExecutionPlan plan = responseEntity.entity();
            if (plan == null) {
                throw new IllegalStateException("模型未返回有效执行计划");
            }
            Map<String, Object> completed = new java.util.LinkedHashMap<>();
            completed.put("model", credential.modelName());
            completed.put("durationMs", System.currentTimeMillis() - started);
            ChatResponse response = responseEntity.response();
            if (response != null && response.getMetadata() != null && response.getMetadata().getUsage() != null) {
                completed.put("promptTokens", response.getMetadata().getUsage().getPromptTokens());
                completed.put("completionTokens", response.getMetadata().getUsage().getCompletionTokens());
                completed.put("totalTokens", response.getMetadata().getUsage().getTotalTokens());
            }
            publish(run, "model.completed", "plan", "SUCCEEDED", completed);
            return plan;
        } catch (Exception e) {
            Map<String, Object> failure = new java.util.LinkedHashMap<>();
            failure.put("message", safeMessage(e));
            failure.put("durationMs", System.currentTimeMillis() - started);
            publish(run, "model.failed", "plan", "FAILED", failure);
            publish(run, "node.failed", "plan", "FAILED", failure);
            throw e;
        }
    }

    private void publishMemoryEvent(AgentLabRun run, RouteDecision route, String mode) {
        if (!run.isMemoryEnabled()) {
            publish(run, "node.skipped", "memory", "SKIPPED", Map.of(
                    "enabled", false, "reason", "记忆开关已关闭", "mode", mode));
            return;
        }
        String conversationId = "agent-lab:" + run.getId();
        publish(run, "node.started", "memory", "RUNNING", Map.of(
                "advisor", "MessageChatMemoryAdvisor",
                "conversationId", conversationId,
                "components", List.of("ChatMemory", "MessageWindowChatMemory", "MemoryAdvisor.CONVERSATION_ID"),
                "mode", mode));
        publish(run, "node.completed", "memory", "SUCCEEDED", Map.of(
                "enabled", true,
                "conversationId", conversationId,
                "memoryMessages", agentChatClientFactory.memoryMessageCount(conversationId),
                "mode", mode));
    }

    private void publishAuthorizationCheck(AgentLabRun run, RouteDecision route, ExecutionPlan plan, int iteration) {
        if (!run.isAuthEnabled()) {
            publish(run, "node.skipped", "auth", "SKIPPED", Map.of(
                    "enabled", false, "iteration", iteration, "reason", "权限检查开关已关闭"));
            return;
        }
        publish(run, "node.started", "auth", "RUNNING", Map.of(
                "api", "PermissionService.check(authentication, toolCall)",
                "iteration", iteration,
                "components", List.of("Spring Security Authentication", "PermissionService", "ToolCallback whitelist")));
        publish(run, "node.completed", "auth", "SUCCEEDED", Map.of(
                "enabled", true,
                "allowed", route != null && route.needsTools() && plan.useTools(),
                "policy", "工具白名单 + 只读课程工具",
                "iteration", iteration));
    }

    private void finish(AgentLabRun run, String status, String eventType, Map<String, Object> payload) {
        run.setStatus(status);
        run.setCompletedAt(LocalDateTime.now());
        runRepository.save(run);
        publish(run, eventType, null, status, payload);
    }

    @Transactional
    protected void publish(AgentLabRun run, String eventType, String nodeId, String status, Map<String, Object> payload) {
        Object lock = eventLocks.computeIfAbsent(run.getId(), ignored -> new Object());
        AgentLabEventVO saved;
        synchronized (lock) {
            AgentLabEvent event = new AgentLabEvent();
            event.setRunId(run.getId());
            event.setSequenceNumber(eventRepository.countByRunId(run.getId()) + 1);
            event.setEventType(eventType);
            event.setNodeId(nodeId);
            event.setStatus(status);
            event.setPayload(toJson(payload));
            saved = AgentLabEventVO.from(eventRepository.save(event));
        }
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
        if (message == null || message.isBlank()) {
            return e.getClass().getSimpleName();
        }
        return redact(message.substring(0, Math.min(message.length(), 500)));
    }

    private boolean isTimedOut(AgentLabRun run) {
        return run.getStartedAt() != null && run.getTimeoutSeconds() > 0
                && java.time.Duration.between(run.getStartedAt(), LocalDateTime.now()).toSeconds() >= run.getTimeoutSeconds();
    }

    private String redact(String value) {
        return value.replaceAll("(?i)(api[-_ ]?key|authorization|token)(\\s*[:=]\\s*)[^,;\\s]+", "$1$2[REDACTED]");
    }

    private String summarize(String value, int limit) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String compact = value.replaceAll("\\s+", " ").trim();
        return redact(compact.substring(0, Math.min(compact.length(), limit)));
    }
}
