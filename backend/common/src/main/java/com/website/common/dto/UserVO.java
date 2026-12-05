package com.website.common.dto;

/**
 * 返回给前端的用户视图对象（不含密码等敏感字段）。
 */
public record UserVO(Long id, String username, String nickname, String avatarUrl) {
}
