package com.website.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改密码请求：需要校验原密码，并校验新密码格式。
 */
public record ChangePasswordRequest(
        @NotBlank(message = "当前密码不能为空")
        String oldPassword,

        @NotBlank(message = "新密码不能为空")
        @Size(min = 6, max = 64, message = "新密码长度需在 6-64 之间")
        String newPassword
) {
}
