package com.website.auth.controller;

import com.website.common.dto.ChangePasswordRequest;
import com.website.common.dto.LoginRequest;
import com.website.common.dto.LoginResponse;
import com.website.common.dto.RegisterRequest;
import com.website.common.dto.UpdateAvatarRequest;
import com.website.common.dto.UpdateProfileRequest;
import com.website.common.dto.UserVO;
import com.website.common.exception.BizException;
import com.website.common.result.Result;
import com.website.common.result.ResultCode;
import com.website.auth.service.AuthService;
import com.website.auth.service.AuthTokenService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证与个人中心接口。路径统一挂在 /api/v1/auth 下，由网关路由转发过来。
 * 除 login/register 外的接口都需要登录，网关校验凭证后通过 X-User-Id 透传当前用户。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthTokenService authTokenService;

    public AuthController(AuthService authService, AuthTokenService authTokenService) {
        this.authService = authService;
        this.authTokenService = authTokenService;
    }

    /** 登录 */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    /** 注册 */
    @PostMapping("/register")
    public Result<UserVO> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(request));
    }

    /** 注销当前登录凭证 */
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        String token = requireToken(authorization);
        // 网关已经校验过凭证；这里再校验一次，保证直连 auth 服务时也不会无条件返回成功。
        authTokenService.validate(token);
        authTokenService.logout(token);
        return Result.ok();
    }

    /** 当前用户资料 */
    @GetMapping("/me")
    public Result<UserVO> me(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return Result.ok(authService.getProfile(requireUser(userId)));
    }

    /** 修改密码 */
    @PostMapping("/change-password")
    public Result<Void> changePassword(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                       @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(requireUser(userId), request);
        return Result.ok();
    }

    /** 更新头像 */
    @PostMapping("/avatar")
    public Result<UserVO> updateAvatar(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                       @Valid @RequestBody UpdateAvatarRequest request) {
        return Result.ok(authService.updateAvatar(requireUser(userId), request));
    }

    /** 更新个人资料（昵称） */
    @PostMapping("/profile")
    public Result<UserVO> updateProfile(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                        @Valid @RequestBody UpdateProfileRequest request) {
        return Result.ok(authService.updateProfile(requireUser(userId), request));
    }

    /** 网关已校验过凭证；若直接绕过网关调用则拒绝 */
    private Long requireUser(Long userId) {
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }

    private String requireToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        String token = authorization.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return token;
    }
}
