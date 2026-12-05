package com.website.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 注册请求。
 * 校验规则：
 * - 用户名：3-32 位，只能字母/数字/下划线
 * - 密码：6-64 位
 * - 昵称：可选，最长 32 位（过长会超出 RSA 加密明文上限，也影响 token 体积）
 */
public record RegisterRequest(
        @NotBlank(message = "用户名不能为空")
        @Pattern(regexp = "^[a-zA-Z0-9_]{3,32}$", message = "用户名需为 3-32 位字母、数字或下划线")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(min = 6, max = 64, message = "密码长度需在 6-64 之间")
        String password,

        @Size(max = 32, message = "昵称最长 32 位")
        String nickname
) {
}
