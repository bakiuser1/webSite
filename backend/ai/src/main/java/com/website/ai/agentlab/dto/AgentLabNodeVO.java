package com.website.ai.agentlab.dto;

import java.util.List;

public record AgentLabNodeVO(
        String id,
        String title,
        String subtitle,
        String type,
        String description,
        String springAiApi,
        List<String> components,
        List<String> prerequisites,
        String code,
        List<String> exercises
) {
}
