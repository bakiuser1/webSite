package com.website.ai.dto;

import java.time.LocalDateTime;

/**
 * 消息视图对象。
 */
public record MessageVO(String role, String content, LocalDateTime createdAt) {
}
