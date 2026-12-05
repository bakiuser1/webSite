package com.website.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 新建或整篇保存笔记的请求。标题、正文、所属分组一起提交。
 * 来源字段只在新建时生效，保存已有笔记时忽略；不传则记为手动输入。
 */
public record NoteSaveRequest(
        Long groupId,
        @NotBlank(message = "标题不能为空")
        @Size(max = 100, message = "标题不能超过 100 个字")
        String title,
        @Size(max = 200000, message = "正文过长")
        String content,
        @Size(max = 16, message = "来源类型不合法")
        String sourceType,
        @Size(max = 5, message = "来源对话最多 5 个")
        List<Long> sourceConversationIds
) {
}
