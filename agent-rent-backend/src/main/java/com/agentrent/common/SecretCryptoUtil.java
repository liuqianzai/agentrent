package com.agentrent.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 敏感密钥 AES-GCM 加解密与掩码工具
 */
@Component
public class SecretCryptoUtil {

    private static final String PREFIX = "ENC:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec keySpec;
    private final SecureRandom secureRandom = new SecureRandom();

    public SecretCryptoUtil(
            @Value("${app.security.crypto-secret:${app.jwt.secret:AgentRentMvpSecretKeyForJwtAuthentication2026LongEnough}}") String secret) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(secret.getBytes(StandardCharsets.UTF_8));
            this.keySpec = new SecretKeySpec(hash, "AES");
        } catch (Exception ex) {
            throw new IllegalStateException("初始化密钥工具失败", ex);
        }
    }

    public String encrypt(String plain) {
        if (!StringUtils.hasText(plain)) {
            return "";
        }
        String trimmed = plain.trim();
        if (trimmed.startsWith(PREFIX)) {
            return trimmed;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(trimmed.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[IV_LENGTH + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, IV_LENGTH);
            System.arraycopy(encrypted, 0, combined, IV_LENGTH, encrypted.length);
            return PREFIX + Base64.getEncoder().encodeToString(combined);
        } catch (Exception ex) {
            throw new BusinessException("密钥加密失败");
        }
    }

    public String decrypt(String stored) {
        if (!StringUtils.hasText(stored)) {
            return "";
        }
        String trimmed = stored.trim();
        if (!trimmed.startsWith(PREFIX)) {
            return trimmed;
        }
        try {
            byte[] combined = Base64.getDecoder().decode(trimmed.substring(PREFIX.length()));
            if (combined.length <= IV_LENGTH) {
                throw new BusinessException("密钥密文格式无效");
            }
            byte[] iv = new byte[IV_LENGTH];
            byte[] ciphertext = new byte[combined.length - IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH);
            System.arraycopy(combined, IV_LENGTH, ciphertext, 0, ciphertext.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException("密钥解密失败");
        }
    }

    public String mask(String stored) {
        String plain = decrypt(stored);
        if (!StringUtils.hasText(plain)) {
            return "";
        }
        if (plain.length() <= 8) {
            return "****";
        }
        return plain.substring(0, 4) + "****" + plain.substring(plain.length() - 4);
    }

    public boolean isMasked(String value) {
        return value != null && value.contains("****");
    }
}
