package com.website.ai.agentlab.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 创建 Agent Lab 运行的参数。dry-run 可以在没有模型配置时执行。 */
public record AgentLabRunRequest(
        @NotBlank @Size(max = 64) String lessonId,
        @NotBlank @Size(max = 2048) String goal,
        @Size(max = 16) String mode,
        Long modelConfigId,
        @NotNull @Min(0) @Max(1) Double temperature,
        @NotNull @Min(128) @Max(8192) Integer maxTokens,
        @NotNull @Min(1) @Max(10) Integer maxIterations,
        @NotNull @Min(1) @Max(120) Integer timeoutSeconds,
        Boolean authEnabled,
        Boolean memoryEnabled,
        Boolean ragEnabled,
        Boolean toolsEnabled,
        Boolean reflectionEnabled,
        Boolean streamingEnabled,
        @Min(1) @Max(20) Integer topK
) {
    public AgentLabRunRequest(String lessonId, String goal, String mode, Long modelConfigId,
                              Double temperature, Integer maxTokens, Integer maxIterations,
                              Integer timeoutSeconds) {
        this(lessonId, goal, mode, modelConfigId, temperature, maxTokens, maxIterations, timeoutSeconds,
                true, true, true, true, true, true, 3);
    }

    public String normalizedMode() {
        return mode == null || mode.isBlank() ? "dry-run" : mode.trim().toLowerCase();
    }
}
