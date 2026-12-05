package com.website.ai.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 笔记详情（含正文）。
 */
public record NoteDetailVO(Long id, Long groupId, String title, String content, String sourceType,
                           List<Long> sourceConversationIds, LocalDateTime createdAt, LocalDateTime updatedAt) {
}
