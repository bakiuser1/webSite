package com.website.ai.agentlab.repository;

import com.website.ai.agentlab.entity.AgentLabEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentLabEventRepository extends JpaRepository<AgentLabEvent, Long> {

    List<AgentLabEvent> findByRunIdOrderBySequenceNumberAsc(Long runId);

    List<AgentLabEvent> findByRunIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(Long runId, long sequenceNumber);

    long countByRunId(Long runId);
}
