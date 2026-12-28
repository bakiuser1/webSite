package com.website.ai.agentlab.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.website.ai.agentlab.entity.AgentLabRun;
import com.website.ai.agentlab.model.RouteDecision;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

@Service
public class AgentToolExecutionService {
    private static final Set<String> ALLOWED_TOOLS = Set.of("searchSpringAiLesson");
    private final ObjectMapper objectMapper;
    private final ToolCallback toolCallback;

    @Autowired
    public AgentToolExecutionService(ObjectMapper objectMapper, AgentLabTools tools) {
        this(objectMapper, MethodToolCallbackProvider.builder().toolObjects(tools).build().getToolCallbacks()[0]);
    }

    /**
     * Constructor used by focused unit tests to exercise the permission gate with
     * a synthetic callback. The Spring-managed constructor above remains the
     * production entry point.
     */
    AgentToolExecutionService(ObjectMapper objectMapper, ToolCallback toolCallback) {
        this.objectMapper = objectMapper;
        this.toolCallback = toolCallback;
    }

    public String execute(AgentLabRun run, RouteDecision route, BiConsumer<String, Map<String, Object>> publish) {
        return execute(run, route, route != null && route.needsTools(), publish);
    }

    public String execute(AgentLabRun run, RouteDecision route, boolean toolsAllowed,
                          BiConsumer<String, Map<String, Object>> publish) {
        String toolName = toolCallback.getToolDefinition().name();
        if (route == null || !route.needsTools() || !toolsAllowed) {
            publish.accept("tool.skipped", Map.of("tool", toolName,
                    "reason", route == null || !route.needsTools()
                            ? "RouteDecision.needsTools=false" : "ExecutionPlan.useTools=false"));
            return "工具未执行";
        }
        publish.accept("tool.requested", Map.of("tool", toolName,
                "description", toolCallback.getToolDefinition().description(),
                "inputSchema", toolCallback.getToolDefinition().inputSchema(),
                "permission", ALLOWED_TOOLS.contains(toolName) ? "allowed" : "denied"));
        if (!ALLOWED_TOOLS.contains(toolName)) {
            publish.accept("tool.denied", Map.of("tool", toolName, "reason", "工具不在白名单"));
            return "工具调用被权限白名单拒绝";
        }
        try {
            long started = System.currentTimeMillis();
            String result = toolCallback.call(objectMapper.writeValueAsString(Map.of("query", run.getGoal())));
            publish.accept("tool.completed", Map.of("tool", toolName,
                    "durationMs", System.currentTimeMillis() - started,
                    "resultLength", result == null ? 0 : result.length(),
                    "resultSummary", summarize(result)));
            return result == null ? "工具返回空结果" : result;
        } catch (JsonProcessingException e) {
            publish.accept("tool.failed", Map.of("tool", toolName, "message", "工具参数序列化失败"));
            return "工具参数序列化失败";
        } catch (Exception e) {
            publish.accept("tool.failed", Map.of("tool", toolName, "message", safeMessage(e)));
            return "工具执行失败：" + safeMessage(e);
        }
    }

    private String summarize(String result) {
        return result == null ? "" : result.substring(0, Math.min(result.length(), 280));
    }

    private String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName()
                : message.substring(0, Math.min(message.length(), 300));
    }
}
