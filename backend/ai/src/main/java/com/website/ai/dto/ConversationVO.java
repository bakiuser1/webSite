package com.website.ai.dto;

import java.time.LocalDateTime;

/**
 * 会话视图对象。
 */
public record ConversationVO(Long id, String title, Long modelConfigId, LocalDateTime updatedAt) {
}
