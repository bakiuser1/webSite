package com.website.auth.service.impl;

import com.website.common.dto.ChangePasswordRequest;
import com.website.common.dto.LoginRequest;
import com.website.common.dto.LoginResponse;
import com.website.common.dto.RegisterRequest;
import com.website.common.dto.UpdateAvatarRequest;
import com.website.common.dto.UpdateProfileRequest;
import com.website.common.dto.UserVO;
import com.website.common.entity.SysUser;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import com.website.auth.repository.UserRepository;
import com.website.auth.service.AuthService;
import com.website.auth.service.AuthTokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthTokenService authTokenService;

    public AuthServiceImpl(UserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           AuthTokenService authTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authTokenService = authTokenService;
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        SysUser user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new BizException(ResultCode.LOGIN_FAILED));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BizException(ResultCode.LOGIN_FAILED);
        }

        // 签发登录凭证：序列化用户 → RSA 加密 → 存 Redis
        return authTokenService.issue(user);
    }

    @Override
    @Transactional
    public UserVO register(RegisterRequest request) {
        String username = request.username().trim();

        // 重复用户检查（第一道：显式查询）
        if (userRepository.existsByUsername(username)) {
            throw new BizException(ResultCode.USER_EXISTS);
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setNickname(request.nickname() == null || request.nickname().isBlank()
                ? username : request.nickname().trim());

        try {
            userRepository.save(user);
        } catch (DataIntegrityViolationException e) {
            // 重复用户检查（第二道：唯一约束兜底，防并发注册穿透）
            log.warn("用户名 {} 并发注册冲突", username);
            throw new BizException(ResultCode.USER_EXISTS);
        }

        return toVO(user);
    }

    @Override
    public UserVO getProfile(Long userId) {
        SysUser user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ResultCode.USER_NOT_FOUND));
        return toVO(user);
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        SysUser user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ResultCode.USER_NOT_FOUND));
        // 校验当前密码
        if (!passwordEncoder.matches(request.oldPassword(), user.getPassword())) {
            throw new BizException(ResultCode.PASSWORD_ERROR);
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    @Override
    @Transactional
    public UserVO updateAvatar(Long userId, UpdateAvatarRequest request) {
        SysUser user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ResultCode.USER_NOT_FOUND));
        user.setAvatarUrl(request.avatarUrl());
        userRepository.save(user);
        return toVO(user);
    }

    @Override
    @Transactional
    public UserVO updateProfile(Long userId, UpdateProfileRequest request) {
        SysUser user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ResultCode.USER_NOT_FOUND));
        if (request.nickname() != null) {
            user.setNickname(request.nickname().trim());
        }
        userRepository.save(user);
        return toVO(user);
    }

    private UserVO toVO(SysUser user) {
        return new UserVO(user.getId(), user.getUsername(), user.getNickname(), user.getAvatarUrl());
    }
}
