package com.website.ai.repository;

import com.website.ai.entity.AiAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiAttachmentRepository extends JpaRepository<AiAttachment, Long> {

    List<AiAttachment> findByConversationIdOrderByIdAsc(Long conversationId);

    long countByConversationId(Long conversationId);

    Optional<AiAttachment> findByIdAndUserId(Long id, Long userId);
}
