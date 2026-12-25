package com.website.ai.agentlab.dto;

import java.util.List;

public record AgentLabLessonVO(
        String id,
        String title,
        String level,
        int order,
        String objective,
        String springAiVersion,
        List<AgentLabNodeVO> nodes
) {
}
