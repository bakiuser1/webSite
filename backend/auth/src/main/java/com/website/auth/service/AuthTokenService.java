package com.website.auth.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.website.common.dto.LoginResponse;
import com.website.common.dto.UserVO;
import com.website.common.entity.SysUser;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import com.website.common.util.RsaUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 登录凭证服务：负责「序列化 → RSA 加密 → 存 Redis → 校验」。
 * 登录凭证（token）= RSA 加密后的用户 JSON；Redis 中以 token 为 key、用户 JSON 为 value。
 */
@Service
public class AuthTokenService {

    private final RsaUtil rsaUtil;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;
    private final long ttlMs;

    public AuthTokenService(RsaUtil rsaUtil,
                            ObjectMapper objectMapper,
                            StringRedisTemplate redisTemplate,
                            @Value("${auth.token.ttl:86400000}") long ttlMs) {
        this.rsaUtil = rsaUtil;
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
        this.ttlMs = ttlMs;
    }

    /** 登录成功后签发凭证：序列化用户 → RSA 加密 → 存入 Redis */
    public LoginResponse issue(SysUser user) {
        String json = writeJson(user);
        String token = rsaUtil.encrypt(json);
        redisTemplate.opsForValue().set(token, json, Duration.ofMillis(ttlMs));
        return new LoginResponse(token, toVO(user));
    }

    /** 校验凭证：从 Redis 读取用户信息，不存在或已过期则抛 401 */
    public SysUser validate(String token) {
        String json = redisTemplate.opsForValue().get(token);
        if (json == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return readJson(json);
    }

    /** 注销：删除凭证 */
    public void logout(String token) {
        redisTemplate.delete(token);
    }

    private String writeJson(SysUser user) {
        try {
            return objectMapper.writeValueAsString(user);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("用户信息序列化失败", e);
        }
    }

    private SysUser readJson(String json) {
        try {
            return objectMapper.readValue(json, SysUser.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("用户信息反序列化失败", e);
        }
    }

    private UserVO toVO(SysUser user) {
        return new UserVO(user.getId(), user.getUsername(), user.getNickname(), user.getAvatarUrl());
    }
}
