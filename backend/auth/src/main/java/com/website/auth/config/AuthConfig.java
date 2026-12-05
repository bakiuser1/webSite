package com.website.auth.config;

import com.website.common.util.RsaUtil;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.KeyPair;

/**
 * 登录模块的公共 Bean：RsaUtil（签发凭证）与 PasswordEncoder（BCrypt）。
 */
@Configuration
public class AuthConfig {

    /** 每次启动生成一对 RSA 密钥；token 校验走 Redis，密钥无需跨重启持久化 */
    @Bean
    public RsaUtil rsaUtil() {
        KeyPair keyPair = RsaUtil.generateKeyPair();
        return new RsaUtil(keyPair.getPublic(), keyPair.getPrivate());
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
