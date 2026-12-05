package com.website.ai.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 从对话提炼笔记的请求。modelConfigId 为空时用该用户第一个可用的模型配置。
 */
public record ExtractRequest(
        @NotEmpty(message = "请选择对话")
        @Size(max = 5, message = "一次最多选择 5 个对话")
        List<Long> conversationIds,
        Long modelConfigId
) {
}
