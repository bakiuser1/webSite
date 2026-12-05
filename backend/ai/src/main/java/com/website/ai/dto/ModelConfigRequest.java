package com.website.ai.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 模型配置创建/更新请求。apiKey 在创建时必填，更新时留空表示不修改。
 */
public record ModelConfigRequest(
        @NotBlank(message = "模型服务商不能为空") String provider,
        @NotBlank(message = "模型名称不能为空") String modelName,
        String apiKey,
        String baseUrl
) {
}
