package com.website.ai.dto;

/**
 * 模型配置视图对象：apiKey 脱敏展示。
 */
public record ModelConfigVO(Long id, String provider, String modelName, String maskedKey, String baseUrl, boolean enabled) {
}
