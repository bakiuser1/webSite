package com.website.ai.agentlab.model;

import java.util.List;

public record EvaluationResult(int score, boolean passed, List<String> issues, boolean shouldRetry) {
}
