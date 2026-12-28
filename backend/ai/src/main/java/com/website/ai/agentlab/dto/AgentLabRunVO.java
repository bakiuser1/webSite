package com.website.ai.agentlab.dto;

import com.website.ai.agentlab.entity.AgentLabRun;

import java.time.LocalDateTime;

public record AgentLabRunVO(
        Long id,
        String lessonId,
        String goal,
        String mode,
        Long modelConfigId,
        double temperature,
        int maxTokens,
        int maxIterations,
        int timeoutSeconds,
        boolean authEnabled,
        boolean memoryEnabled,
        boolean ragEnabled,
        boolean toolsEnabled,
        boolean reflectionEnabled,
        boolean streamingEnabled,
        int topK,
        String status,
        boolean cancelRequested,
        LocalDateTime createdAt,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        LocalDateTime updatedAt
) {
    public static AgentLabRunVO from(AgentLabRun run) {
        return new AgentLabRunVO(run.getId(), run.getLessonId(), run.getGoal(), run.getMode(),
                run.getModelConfigId(), run.getTemperature(), run.getMaxTokens(), run.getMaxIterations(),
                run.getTimeoutSeconds(), run.isAuthEnabled(), run.isMemoryEnabled(), run.isRagEnabled(),
                run.isToolsEnabled(), run.isReflectionEnabled(), run.isStreamingEnabled(), run.getTopK(),
                run.getStatus(), run.isCancelRequested(), run.getCreatedAt(),
                run.getStartedAt(), run.getCompletedAt(), run.getUpdatedAt());
    }
}
