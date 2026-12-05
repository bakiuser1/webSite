package com.website.common.dto;

import jakarta.validation.constraints.Size;

/**
 * 修改个人资料请求（当前仅昵称，可扩展）。
 */
public record UpdateProfileRequest(
        @Size(max = 32, message = "昵称最长 32 位")
        String nickname
) {
}
