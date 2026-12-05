package com.website.common.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 更新头像请求：只提交图床返回的头像 URL。
 */
public record UpdateAvatarRequest(
        @NotBlank(message = "头像地址不能为空")
        String avatarUrl
) {
}
