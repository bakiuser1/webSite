package com.website.ai.agentlab.dto;

import com.website.ai.agentlab.entity.AgentLabEvent;

import java.time.LocalDateTime;

public record AgentLabEventVO(
        Long id,
        Long runId,
        long sequence,
        String type,
        String nodeId,
        String status,
        String payload,
        LocalDateTime createdAt
) {
    public static AgentLabEventVO from(AgentLabEvent event) {
        return new AgentLabEventVO(event.getId(), event.getRunId(), event.getSequenceNumber(),
                event.getEventType(), event.getNodeId(), event.getStatus(), event.getPayload(), event.getCreatedAt());
    }
}
