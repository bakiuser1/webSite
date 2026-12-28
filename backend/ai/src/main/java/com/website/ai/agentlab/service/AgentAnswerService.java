package com.website.ai.agentlab.service;

import com.website.ai.agentlab.entity.AgentLabRun;
import com.website.ai.agentlab.model.RouteDecision;
import com.website.ai.agentlab.model.ExecutionPlan;
import com.website.ai.dto.ModelCredential;
import com.website.ai.service.ModelConfigService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
public class AgentAnswerService {
    private final ModelConfigService modelConfigService;
    private final AgentChatClientFactory chatClientFactory;

    public AgentAnswerService(ModelConfigService modelConfigService, AgentChatClientFactory chatClientFactory) {
        this.modelConfigService = modelConfigService;
        this.chatClientFactory = chatClientFactory;
    }

    public String answer(AgentLabRun run, RouteDecision route, String retrievedContext, String toolResult, int iteration) {
        return answer(run, route, null, retrievedContext, toolResult, iteration, List.of());
    }

    public String answer(AgentLabRun run, RouteDecision route, ExecutionPlan plan,
                         String retrievedContext, String toolResult, int iteration,
                         List<String> previousIssues) {
        ModelCredential credential = modelConfigService.resolve(run.getUserId(), run.getModelConfigId());
        String conversationId = run.isMemoryEnabled() ? "agent-lab:" + run.getId() + ":answer" : null;
        ChatClient client = chatClientFactory.create(credential, run.getTemperature(), run.getMaxTokens(), conversationId);
        var prompt = client.prompt()
                .system("你是 Agent Lab 的最终回答节点。请基于用户目标、请求分类、检索上下文和工具观察结果给出准确、简洁、可学习的回答。"
                        + "如果上下文不足，请明确说明限制。当前迭代：" + iteration)
                .user("用户目标：" + run.getGoal() + "\n分类：" + route
                        + "\n本轮计划：" + plan
                        + "\n检索上下文：\n" + retrievedContext + "\n工具观察：\n" + toolResult
                        + "\n上一轮反思问题：" + (previousIssues == null ? List.of() : previousIssues));
        if (run.isStreamingEnabled()) {
            List<String> chunks = prompt.stream().content().collectList().block();
            return chunks == null ? "" : String.join("", chunks);
        }
        return Objects.requireNonNullElse(prompt.call().content(), "");
    }
}
