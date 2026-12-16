package com.quzhijie.server.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenServiceTest {
    private static final String SECRET = "isolated-auth-test-signing-key-0d85c25a8d2e";
    private final JwtTokenService tokens = new JwtTokenService(SECRET, Duration.ofMinutes(15), Duration.ofDays(7));

    @Test
    void rejectsTokensSignedByAnotherKey() {
        var other = new JwtTokenService("different-isolated-auth-test-key-fc47fe48",
                Duration.ofMinutes(15), Duration.ofDays(7));
        var token = other.createAccessToken("test-admin", "ROLE_ADMIN", 0);

        assertThatThrownBy(() -> tokens.decodeAccessToken(token.getTokenValue())).isInstanceOf(JwtException.class);
    }

    @Test
    void refreshEndpointDoesNotAcceptAnAccessToken() {
        var token = tokens.createAccessToken("test-admin", "ROLE_ADMIN", 0);

        assertThatThrownBy(() -> tokens.decodeRefreshToken(token.getTokenValue())).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsExpiredAccessTokens() {
        var key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var encoder = NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer("blog").subject("test-admin").id("expired-test-token")
                .issuedAt(now.minusSeconds(900)).expiresAt(now.minusSeconds(1))
                .claim("type", "ACCESS").claim("role", "ROLE_ADMIN")
                .build();
        var token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims));

        assertThatThrownBy(() -> tokens.decodeAccessToken(token.getTokenValue())).isInstanceOf(JwtException.class);
    }

    @Test
    void refreshTokensHaveIndependentIdentifiers() {
        var first = tokens.createRefreshToken("test-admin", 0);
        var second = tokens.createRefreshToken("test-admin", 0);

        assertThat(tokens.decodeRefreshToken(first.getTokenValue()).getId()).isNotEqualTo(second.getId());
    }
}
