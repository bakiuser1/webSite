package com.website.common.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求。
 * 使用 Java record 减少样板代码，校验注解直接写在组件上。
 */
public record LoginRequest(
        @NotBlank(message = "用户名不能为空") String username,
        @NotBlank(message = "密码不能为空") String password
) {
}
