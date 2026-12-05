package com.website.ai.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 创建会话请求。
 */
public record ConversationCreateRequest(
        @NotBlank(message = "会话标题不能为空") String title,
        Long modelConfigId
) {
}
