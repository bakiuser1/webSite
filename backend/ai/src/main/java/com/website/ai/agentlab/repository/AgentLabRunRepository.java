package com.website.ai.agentlab.repository;

import com.website.ai.agentlab.entity.AgentLabRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AgentLabRunRepository extends JpaRepository<AgentLabRun, Long> {

    Optional<AgentLabRun> findByIdAndUserId(Long id, Long userId);

    List<AgentLabRun> findTop30ByUserIdOrderByCreatedAtDesc(Long userId);
}
