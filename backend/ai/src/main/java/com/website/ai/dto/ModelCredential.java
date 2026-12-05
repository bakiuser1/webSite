package com.website.ai.dto;

/**
 * 解密后的模型调用凭据（仅服务端内部使用，绝不返回给前端）。
 */
public record ModelCredential(String modelName, String baseUrl, String apiKey) {
}
