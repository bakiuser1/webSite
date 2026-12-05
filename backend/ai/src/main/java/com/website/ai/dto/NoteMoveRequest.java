package com.website.ai.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 批量移动笔记到目标分组。groupId 为空表示移到「未分组」。
 */
public record NoteMoveRequest(
        @NotEmpty(message = "没有选择笔记")
        @Size(max = 200, message = "一次最多移动 200 篇")
        List<Long> ids,
        Long groupId
) {
}
