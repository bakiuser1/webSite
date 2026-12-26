package com.website.ai.agentlab.repository;

import com.website.ai.agentlab.entity.AgentLabLessonProgress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AgentLabLessonProgressRepository extends JpaRepository<AgentLabLessonProgress, Long> {
    List<AgentLabLessonProgress> findByUserIdOrderByUpdatedAtDesc(Long userId);
    Optional<AgentLabLessonProgress> findByUserIdAndLessonId(Long userId, String lessonId);
}
