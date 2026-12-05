package com.website.auth.service;

import com.website.common.dto.ChangePasswordRequest;
import com.website.common.dto.LoginRequest;
import com.website.common.dto.LoginResponse;
import com.website.common.dto.RegisterRequest;
import com.website.common.dto.UpdateAvatarRequest;
import com.website.common.dto.UpdateProfileRequest;
import com.website.common.dto.UserVO;

/**
 * 认证与个人中心服务接口。
 */
public interface AuthService {

    /** 登录：校验账号密码，签发登录凭证 */
    LoginResponse login(LoginRequest request);

    /** 注册：创建新用户 */
    UserVO register(RegisterRequest request);

    /** 获取当前用户资料 */
    UserVO getProfile(Long userId);

    /** 修改密码：校验原密码 + 新密码格式 */
    void changePassword(Long userId, ChangePasswordRequest request);

    /** 更新头像 URL */
    UserVO updateAvatar(Long userId, UpdateAvatarRequest request);

    /** 更新个人资料（昵称等） */
    UserVO updateProfile(Long userId, UpdateProfileRequest request);
}
