package com.website.ai.config;

import com.website.common.util.AesUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * AES 加解密 Bean：用于模型 API Key 的加密存储与解密调用。
 */
@Configuration
public class AesConfig {

    @Bean
    public AesUtil aesUtil(@Value("${ai.encrypt-key}") String key) {
        return new AesUtil(key);
    }
}
