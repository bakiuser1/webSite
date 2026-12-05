package com.website.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 生成文件请求：让模型根据需求生成一个可下载的文件。
 */
public record GenerateFileRequest(
        @NotNull(message = "会话不能为空") Long conversationId,
        @NotNull(message = "模型配置不能为空") Long modelConfigId,
        @NotBlank(message = "文件需求不能为空") String prompt,
        @NotBlank(message = "文件名不能为空") String filename
) {
}
