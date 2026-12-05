package com.website.ai.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 笔记列表项（不含正文）。
 */
public record NoteVO(Long id, Long groupId, String title, String sourceType,
                      List<Long> sourceConversationIds, LocalDateTime createdAt, LocalDateTime updatedAt) {
}
