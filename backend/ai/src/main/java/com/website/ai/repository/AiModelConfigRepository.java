package com.website.ai.repository;

import com.website.ai.entity.AiModelConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiModelConfigRepository extends JpaRepository<AiModelConfig, Long> {

    List<AiModelConfig> findByUserIdOrderByIdAsc(Long userId);

    Optional<AiModelConfig> findByIdAndUserId(Long id, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);
}
