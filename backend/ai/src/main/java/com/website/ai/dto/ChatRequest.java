package com.website.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 聊天请求。
 */
public record ChatRequest(
        @NotNull(message = "会话不能为空") Long conversationId,
        @NotNull(message = "模型配置不能为空") Long modelConfigId,
        @NotBlank(message = "消息内容不能为空") String content,
        List<Long> attachmentIds
) {
}
