package com.quzhijie.server.features.steam.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class SteamKeyCipher {
    private static final String DOMAIN = "blog-steam-config-v1";
    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec masterKey;

    public SteamKeyCipher(@Value("${app.steam.encryption-key:}") String steamKey,
                          @Value("${app.ai.encryption-key:}") String aiKey,
                          @Value("${app.jwt.secret:}") String jwtSecret) {
        this.masterKey = resolveKey(steamKey, aiKey, jwtSecret);
    }

    public boolean ready() {
        return masterKey != null;
    }

    public String encrypt(String value) {
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        try {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, nonce)
                    .doFinal(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array());
        } catch (GeneralSecurityException failure) {
            throw unavailable();
        }
    }

    public String decrypt(String value) {
        try {
            ByteBuffer buffer = ByteBuffer.wrap(Base64.getDecoder().decode(value));
            byte[] nonce = new byte[12];
            buffer.get(nonce);
            byte[] encrypted = new byte[buffer.remaining()];
            buffer.get(encrypted);
            return new String(cipher(Cipher.DECRYPT_MODE, nonce).doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException | BufferUnderflowException failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "无法解密 Steam 密钥，请检查服务器加密密钥");
        }
    }

    private Cipher cipher(int mode, byte[] nonce) throws GeneralSecurityException {
        if (!ready()) throw unavailable();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, masterKey, new GCMParameterSpec(128, nonce));
        return cipher;
    }

    private static SecretKeySpec resolveKey(String steamKey, String aiKey, String jwtSecret) {
        byte[] direct = decode32Bytes(steamKey);
        if (direct != null) return new SecretKeySpec(direct, "AES");
        byte[] fromAi = decode32Bytes(aiKey);
        if (fromAi != null) return derive(fromAi);
        if (jwtSecret != null) {
            byte[] jwtBytes = jwtSecret.trim().getBytes(StandardCharsets.UTF_8);
            if (jwtBytes.length >= 32) return derive(jwtBytes);
        }
        return null;
    }

    private static byte[] decode32Bytes(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            byte[] decoded = Base64.getDecoder().decode(value.trim());
            return decoded.length == 32 ? decoded : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static SecretKeySpec derive(byte[] source) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(source, "HmacSHA256"));
            return new SecretKeySpec(mac.doFinal(DOMAIN.getBytes(StandardCharsets.UTF_8)), "AES");
        } catch (GeneralSecurityException failure) {
            return null;
        }
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "请先配置 BLOG_STEAM_CONFIG_MASTER_KEY（或 BLOG_AI_CONFIG_MASTER_KEY / BLOG_JWT_SECRET）");
    }
}
