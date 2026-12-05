package com.website.common.dto;

/**
 * 登录成功的返回数据：JWT 访问令牌 + 用户信息。
 */
public record LoginResponse(String token, UserVO user) {
}
