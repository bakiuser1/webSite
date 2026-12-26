package com.website.ai.agentlab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgentLabExerciseRequest(
        @NotBlank @Size(max = 64) String nodeId,
        @NotBlank @Size(max = 2048) String answer
) {}
