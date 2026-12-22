package com.quzhijie.server.security;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.util.StringUtils;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class JwtTokenService {
    public static final Duration DIARY_EXPIRATION = Duration.ofDays(3);
    private static final String ISSUER = "blog";
    private static final MacAlgorithm ALGORITHM = MacAlgorithm.HS256;
    private static final OAuth2Error INVALID_TOKEN = new OAuth2Error("invalid_token", "令牌无效", null);

    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;
    private final Duration accessExpiration;
    private final Duration refreshExpiration;

    public JwtTokenService(String secret, Duration accessExpiration, Duration refreshExpiration) {
        if (accessExpiration.toSeconds() < 1 || refreshExpiration.compareTo(accessExpiration) <= 0) {
            throw new IllegalArgumentException("JWT 有效期需为正，且刷新令牌的有效期须长于访问令牌");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secret.isBlank()) {
            keyBytes = new byte[32];
            new SecureRandom().nextBytes(keyBytes);
        } else if (keyBytes.length < 32) {
            throw new IllegalArgumentException("BLOG_JWT_SECRET 至少需要 32 字节");
        }
        var key = new SecretKeySpec(keyBytes, "HmacSHA256");
        this.encoder = NimbusJwtEncoder.withSecretKey(key).algorithm(ALGORITHM).build();
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(ALGORITHM).build();
        this.decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                jwt -> StringUtils.hasText(jwt.getSubject()) && StringUtils.hasText(jwt.getId())
                        && jwt.getExpiresAt() != null && jwt.getExpiresAt().isAfter(Instant.now())
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(INVALID_TOKEN)));
        this.accessExpiration = accessExpiration;
        this.refreshExpiration = refreshExpiration;
    }

    public Jwt decodeAccessToken(String value) {
        Jwt jwt = decode(value, "ACCESS");
        if (!StringUtils.hasText(jwt.getClaimAsString("role"))) {
            throw new JwtValidationException("访问令牌缺少角色", List.of(INVALID_TOKEN));
        }
        return jwt;
    }

    public Jwt decodeRefreshToken(String value) {
        return decode(value, "REFRESH");
    }

    public Jwt decodeDiaryToken(String value) {
        return decodePasscodeToken("DIARY", value);
    }

    public Jwt createDiaryToken(String passcodeId) {
        return createPasscodeToken("DIARY", passcodeId, 0, DIARY_EXPIRATION);
    }

    public Jwt decodePasscodeToken(String scope, String value) {
        return decode(value, passcodeType(scope));
    }

    public Jwt createPasscodeToken(String scope, String passcodeId, int version, Duration lifetime) {
        return create(passcodeId, null, version, passcodeType(scope), lifetime);
    }

    private static String passcodeType(String scope) {
        // Keep the original diary token type so previous grants survive the database upgrade.
        return "DIARY".equals(scope) ? "DIARY" : "PASSCODE_" + scope;
    }

    public Jwt createAccessToken(String username, String role, int version) {
        return create(username, role, version, "ACCESS", accessExpiration);
    }

    public Jwt createRefreshToken(String username, int version) {
        return create(username, null, version, "REFRESH", refreshExpiration);
    }

    public static boolean matchesVersion(Jwt jwt, Integer version) {
        return version != null && version.toString().equals(jwt.getClaimAsString("ver"));
    }

    public Duration refreshExpiration() {
        return refreshExpiration;
    }

    private Jwt decode(String value, String type) {
        Jwt jwt = decoder.decode(value);
        if (!type.equals(jwt.getClaimAsString("type"))) {
            throw new JwtValidationException("令牌类型不匹配", List.of(INVALID_TOKEN));
        }
        return jwt;
    }

    private Jwt create(String username, String role, int version, String type, Duration lifetime) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(username)
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(lifetime))
                .claim("ver", Integer.toString(version))
                .claim("type", type);
        if (role != null) {
            claims.claim("role", role);
        }
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(ALGORITHM).build(), claims.build()));
    }
}
