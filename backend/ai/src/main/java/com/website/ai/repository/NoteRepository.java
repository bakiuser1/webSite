package com.website.ai.repository;

import com.website.ai.entity.Note;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NoteRepository extends JpaRepository<Note, Long> {

    List<Note> findByUserIdOrderByUpdatedAtDesc(Long userId);

    List<Note> findByUserIdAndGroupIdOrderByUpdatedAtDesc(Long userId, Long groupId);

    List<Note> findByUserIdAndGroupIdIsNullOrderByUpdatedAtDesc(Long userId);

    Optional<Note> findByIdAndUserId(Long id, Long userId);

    /** 各分组下的笔记数；未分组（groupId 为空）的条目不在这个结果里 */
    @Query("select n.groupId, count(n) from Note n where n.userId = :userId and n.groupId is not null group by n.groupId")
    List<Object[]> countByGroupId(@Param("userId") Long userId);

    @Modifying
    @Query("update Note n set n.groupId = null where n.groupId = :groupId and n.userId = :userId")
    int clearGroup(@Param("groupId") Long groupId, @Param("userId") Long userId);

    @Modifying
    @Query("update Note n set n.groupId = :groupId, n.updatedAt = CURRENT_TIMESTAMP where n.userId = :userId and n.id in :ids")
    int moveAll(@Param("userId") Long userId, @Param("ids") List<Long> ids, @Param("groupId") Long groupId);
}
