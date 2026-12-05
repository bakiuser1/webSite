package com.website.ai.repository;

import com.website.ai.entity.NoteGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NoteGroupRepository extends JpaRepository<NoteGroup, Long> {

    List<NoteGroup> findByUserIdOrderBySortOrderAscIdAsc(Long userId);

    Optional<NoteGroup> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndName(Long userId, String name);
}
