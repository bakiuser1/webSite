package com.website.ai.dto;

import java.util.List;

/**
 * 提炼结果。只是草稿，不落库；mode 为 CONCAT 表示没有用上模型，内容是原文拼接。
 */
public record ExtractResultVO(String title, String content, String mode, List<Long> conversationIds) {
}
