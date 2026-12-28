package com.website.ai.agentlab.service;

import com.website.ai.agentlab.entity.AgentLabRun;
import com.website.ai.agentlab.model.EvaluationResult;
import com.website.ai.agentlab.model.RouteDecision;
import com.website.ai.agentlab.model.ExecutionPlan;
import com.website.ai.dto.ModelCredential;
import com.website.ai.service.ModelConfigService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;

/** 使用独立 ChatClient 做结构化反思评估。 */
@Service
public class AgentReflectionService {
    private final ModelConfigService modelConfigService;
    private final AgentChatClientFactory chatClientFactory;

    public AgentReflectionService(ModelConfigService modelConfigService, AgentChatClientFactory chatClientFactory) {
        this.modelConfigService = modelConfigService;
        this.chatClientFactory = chatClientFactory;
    }

    public EvaluationResult evaluate(AgentLabRun run, RouteDecision route) {
        return evaluate(run, route, "未生成最终回答");
    }

    public EvaluationResult evaluate(AgentLabRun run, RouteDecision route, String draft) {
        return evaluate(run, route, draft, null, "");
    }

    public EvaluationResult evaluate(AgentLabRun run, RouteDecision route, String draft,
                                    ExecutionPlan plan, String toolResult) {
        ModelCredential credential = modelConfigService.resolve(run.getUserId(), run.getModelConfigId());
        String conversationId = run.isMemoryEnabled() ? "agent-lab:" + run.getId() + ":reflection" : null;
        ChatClient client = chatClientFactory.create(credential, 0.0, run.getMaxTokens(), conversationId);
        return client.prompt()
                .system("你是 Agent 实验评估器。只返回 JSON，字段为 score(0-100)、passed、issues(string数组)、shouldRetry。"
                        + "检查请求分类是否使用允许的 taskType 和 riskLevel，并判断是否需要重试。")
                .user("用户目标：" + run.getGoal() + "\n分类结果：" + route
                        + "\n执行计划：" + plan + "\n工具观察：" + toolResult
                        + "\n最终回答草稿：" + draft)
                .call()
                .entity(EvaluationResult.class);
    }
}
