package com.website.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;

/**
 * 登录模块启动类。端口 8081。
 * 因为 SysUser 实体放在 common 包下，需要用 @EntityScan 显式指定实体扫描路径。
 */
@SpringBootApplication
@EntityScan("com.website.common.entity")
public class AuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}
