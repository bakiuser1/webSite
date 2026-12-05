package com.website.common.util;

import javax.crypto.Cipher;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Base64;

/**
 * RSA 加密工具（纯 Java 类，无 Spring 依赖）。
 * 用途：登录时把序列化后的用户信息用公钥加密成登录凭证（token）。
 * 说明：这里用的是 3072 位密钥，PKCS#1 v1.5 填充，可加密约 383 字节明文，
 *       足以容纳序列化后的用户实体 JSON（密码字段已排除）。
 */
public class RsaUtil {

    private final PublicKey publicKey;
    private final PrivateKey privateKey;

    public RsaUtil(PublicKey publicKey, PrivateKey privateKey) {
        this.publicKey = publicKey;
        this.privateKey = privateKey;
    }

    /** 生成一对 3072 位 RSA 密钥（登录模块启动时生成） */
    public static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(3072);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException("RSA 密钥对生成失败", e);
        }
    }

    /** 公钥加密，返回 URL-safe Base64 字符串 */
    public String encrypt(String plaintext) {
        try {
            Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
            cipher.init(Cipher.ENCRYPT_MODE, publicKey);
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new IllegalStateException("RSA 加密失败", e);
        }
    }

    /** 私钥解密（供需要时反解 token 使用） */
    public String decrypt(String ciphertext) {
        try {
            Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
            cipher.init(Cipher.DECRYPT_MODE, privateKey);
            byte[] decrypted = cipher.doFinal(Base64.getUrlDecoder().decode(ciphertext));
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("RSA 解密失败", e);
        }
    }
}
