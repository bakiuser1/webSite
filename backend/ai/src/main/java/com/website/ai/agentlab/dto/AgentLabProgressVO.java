package com.website.ai.agentlab.dto;

import com.website.ai.agentlab.entity.AgentLabLessonProgress;

import java.time.LocalDateTime;

public record AgentLabProgressVO(String lessonId, int score, boolean completed, String lastAnswer, LocalDateTime updatedAt) {
    public static AgentLabProgressVO from(AgentLabLessonProgress progress) {
        return new AgentLabProgressVO(progress.getLessonId(), progress.getScore(), progress.isCompleted(),
                progress.getLastAnswer(), progress.getUpdatedAt());
    }
}
