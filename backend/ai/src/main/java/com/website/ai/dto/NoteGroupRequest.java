package com.website.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 新建或改名分组的请求。
 */
public record NoteGroupRequest(
        @NotBlank(message = "分组名不能为空")
        @Size(max = 32, message = "分组名不能超过 32 个字")
        String name
) {
}
