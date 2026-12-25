package com.website.ai.agentlab.model;

/**
 * 结构化请求分类结果。该类型直接作为 ChatClient 的 responseEntity 目标，
 * 让学习者可以看到模型输出如何映射为 Java record。
 */
public record RouteDecision(
        String taskType,
        String riskLevel,
        boolean needsRetrieval,
        boolean needsTools
) {
}
