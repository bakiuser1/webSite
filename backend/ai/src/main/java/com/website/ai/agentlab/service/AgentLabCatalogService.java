package com.website.ai.agentlab.service;

import com.website.ai.agentlab.dto.AgentLabLessonVO;
import com.website.ai.agentlab.dto.AgentLabNodeVO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 学习目录的第一版使用服务端静态定义。后续课程内容可以迁移到数据库，接口保持不变。
 */
@Service
public class AgentLabCatalogService {

    private static final String SPRING_AI_VERSION = "1.0.0";

    public List<AgentLabLessonVO> listLessons() {
        return List.of(
                new AgentLabLessonVO(
                        "agent-foundation",
                        "Agent 基础运行链路",
                        "入门",
                        1,
                        "理解一次 Agent 请求如何从 ChatClient 进入模型，再经过分类、记忆、检索、工具和交付。",
                        SPRING_AI_VERSION,
                        foundationNodes()
                ),
                new AgentLabLessonVO(
                        "structured-routing",
                        "结构化输出与请求分类",
                        "基础",
                        2,
                        "用 Java record 接收分类结果，让 Agent 用类型安全的数据选择后续分支。",
                        SPRING_AI_VERSION,
                        List.of(classifyNode())
                ),
                new AgentLabLessonVO(
                        "advisor-memory",
                        "Advisor 链与会话记忆",
                        "进阶",
                        3,
                        "理解 Advisor 的顺序、输入输出修改方式和会话记忆注入。",
                        SPRING_AI_VERSION,
                        List.of(memoryNode())
                )
        );
    }

    private List<AgentLabNodeVO> foundationNodes() {
        return List.of(
                node("goal", "用户目标", "Goal", "input", "创建 ChatClient 请求并准备用户目标。", "ChatClient.prompt().system(...).user(...)",
                        List.of("ChatClient", "Prompt", "UserMessage"), List.of("Spring Boot", "模型配置"),
                        "ChatClient chatClient = ChatClient.builder(chatModel).build();\n\nchatClient.prompt()\n    .system(systemPrompt)\n    .user(goal);", List.of("改变 system prompt", "查看输入消息")),
                classifyNode(),
                memoryNode(),
                node("retrieval", "知识检索", "RAG", "retrieval", "从向量库找到相关文档并追加到模型上下文。", "QuestionAnswerAdvisor + VectorStore",
                        List.of("QuestionAnswerAdvisor", "VectorStore", "EmbeddingModel", "SearchRequest"), List.of("Embedding 模型", "文档数据"),
                        "QuestionAnswerAdvisor advisor = QuestionAnswerAdvisor.builder(vectorStore)\n    .searchRequest(searchRequest)\n    .build();", List.of("改变 Top K", "观察命中文档")),
                node("plan", "任务规划", "Plan", "logic", "将目标和上下文转换为下一步任务计划。", "ChatClient.call().entity(ExecutionPlan.class)",
                        List.of("ChatClient", "StructuredOutputConverter", "ExecutionPlan"), List.of("Java record", "结构化输出"),
                        "ExecutionPlan plan = chatClient.prompt()\n    .system(plannerPrompt)\n    .user(context)\n    .call()\n    .entity(ExecutionPlan.class);", List.of("增加一个计划步骤", "限制最大迭代次数")),
                node("tools", "工具执行", "Tools", "tool", "执行经过白名单和权限校验的 Java 工具。", "ChatClient.tools(...) + ToolCallback",
                        List.of("@Tool", "ToolCallback", "ToolCallingManager"), List.of("工具参数 schema", "权限策略"),
                        "@Tool(description = \"查询课程文档\")\npublic String searchLesson(String query) {\n    return lessonSearch.search(query);\n}", List.of("查看工具参数", "拒绝一个未授权工具")),
                node("reflect", "反思评估", "Reflect", "reflect", "评估草稿是否满足目标，决定结束或重试。", "ChatClient.call().entity(EvaluationResult.class)",
                        List.of("EvaluationResult", "StructuredOutputConverter", "Retry policy"), List.of("验收标准", "最大重试次数"),
                        "EvaluationResult result = evaluator.prompt()\n    .user(draft)\n    .call()\n    .entity(EvaluationResult.class);", List.of("修改通过分数", "触发一次重试")),
                node("answer", "最终交付", "Answer", "output", "将最终上下文交给模型并流式返回回答。", "ChatClient.stream().content()",
                        List.of("ChatClient", "ChatModel", "Flux"), List.of("最终上下文", "输出格式"),
                        "Flux<String> answer = chatClient.prompt()\n    .messages(context)\n    .stream()\n    .content();", List.of("切换 call 和 stream", "查看最终事件"))
        );
    }

    private AgentLabNodeVO classifyNode() {
        return node("classify", "请求分类", "Classify", "logic", "用结构化输出识别任务类型、风险和所需能力。", "ChatClient.call().entity(RouteDecision.class)",
                List.of("ChatClient", "ChatModelCallAdvisor", "StructuredOutputConverter", "RouteDecision"), List.of("Java record", "分类提示词"),
                "record RouteDecision(String taskType, String riskLevel, boolean needsRetrieval, boolean needsTools) {}\n\nRouteDecision route = chatClient.prompt()\n    .system(classifierPrompt)\n    .user(goal)\n    .call()\n    .entity(RouteDecision.class);", List.of("增加一个 taskType", "模拟结构化输出失败"));
    }

    private AgentLabNodeVO memoryNode() {
        return node("memory", "记忆注入", "Memory", "memory", "按会话 ID 读取历史消息并在响应后保存当前轮次。", "MessageChatMemoryAdvisor + MemoryAdvisor.CONVERSATION_ID",
                List.of("MessageChatMemoryAdvisor", "ChatMemory", "MessageWindowChatMemory", "MemoryAdvisor.CONVERSATION_ID"), List.of("conversationId", "ChatMemoryRepository"),
                "chatClient.prompt()\n    .user(goal)\n    .advisors(a -> a.param(\n        MemoryAdvisor.CONVERSATION_ID, conversationId))\n    .call();", List.of("关闭记忆", "改变记忆窗口"));
    }

    private AgentLabNodeVO node(String id, String title, String subtitle, String type, String description,
                                String api, List<String> components, List<String> prerequisites, String code,
                                List<String> exercises) {
        return new AgentLabNodeVO(id, title, subtitle, type, description, api, components, prerequisites, code, exercises);
    }
}
