package com.quzhijie.server.features.auth.service;

import com.quzhijie.server.features.auth.entity.AdminUser;
import com.quzhijie.server.features.auth.mapper.AdminUserMapper;
import com.quzhijie.server.security.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    private final AdminUserMapper users = mock(AdminUserMapper.class);
    private final RedisTokenSessionService sessions = mock(RedisTokenSessionService.class);
    private final JwtTokenService tokens = new JwtTokenService(
            "isolated-auth-test-signing-key-0d85c25a8d2e", Duration.ofMinutes(15), Duration.ofDays(7));
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder(4);

    @Test
    void wrongPasswordDoesNotStartARefreshSession() {
        when(users.findByUsername("test-admin")).thenReturn(admin());

        assertThatThrownBy(() -> service().login("test-admin", "wrong-password"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verifyNoInteractions(sessions);
    }

    @Test
    void refreshRejectsALreadyRotatedToken() {
        when(users.findByUsername("test-admin")).thenReturn(admin());
        when(sessions.rotate(any(), any(), eq(Duration.ofDays(7)))).thenReturn(true, false);
        String original = tokens.createRefreshToken("test-admin", 0).getTokenValue();
        var auth = service();

        var replacement = auth.refresh(original);
        assertThat(replacement.refreshToken()).isNotEqualTo(original);
        assertThatThrownBy(() -> auth.refresh(original))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    private AuthService service() {
        var provider = new DaoAuthenticationProvider(new AdminUserDetailsService(users));
        provider.setPasswordEncoder(passwords);
        return new AuthService(new ProviderManager(provider), users, tokens, sessions, passwords);
    }

    private AdminUser admin() {
        var user = new AdminUser();
        user.setUsername("test-admin");
        user.setPasswordHash(passwords.encode("isolated-fixture-password"));
        user.setEnabled(true);
        user.setRole("ROLE_ADMIN");
        return user;
    }
}
