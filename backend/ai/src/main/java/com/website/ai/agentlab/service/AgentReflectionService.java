package com.website.ai.agentlab.service;

import com.website.ai.agentlab.entity.AgentLabRun;
import com.website.ai.agentlab.model.EvaluationResult;
import com.website.ai.agentlab.model.RouteDecision;
import com.website.ai.dto.ModelCredential;
import com.website.ai.service.ModelConfigService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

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
        ModelCredential credential = modelConfigService.resolve(run.getUserId(), run.getModelConfigId());
        ChatClient client = chatClientFactory.create(credential, 0.0, run.getMaxTokens(),
                "agent-lab:" + run.getId() + ":reflection");
        return client.prompt()
                .system("你是 Agent 实验评估器。只返回 JSON，字段为 score(0-100)、passed、issues(string数组)、shouldRetry。"
                        + "检查请求分类是否使用允许的 taskType 和 riskLevel，并判断是否需要重试。")
                .user("用户目标：" + run.getGoal() + "\n分类结果：" + route)
                .call()
                .entity(EvaluationResult.class);
    }
}
