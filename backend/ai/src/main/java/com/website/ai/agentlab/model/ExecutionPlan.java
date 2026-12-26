package com.website.ai.agentlab.model;

import java.util.List;

/**
 * 规划节点的结构化输出。字段保持简单，方便学习者从 JSON 结果映射回 Java record。
 */
public record ExecutionPlan(String objective, List<String> steps, boolean useTools, String rationale) {
    public ExecutionPlan {
        steps = steps == null ? List.of() : List.copyOf(steps);
        objective = objective == null ? "完成用户目标" : objective;
        rationale = rationale == null ? "根据请求分类和上下文执行" : rationale;
    }
}
