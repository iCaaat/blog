package com.quzhijie.server.features.auth.service;

import com.quzhijie.server.features.auth.dto.TokenResponse;
import com.quzhijie.server.features.auth.mapper.AdminUserMapper;
import com.quzhijie.server.security.JwtTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final AdminUserMapper adminUsers;
    private final JwtTokenService tokens;
    private final RedisTokenSessionService sessions;
    private final PasswordEncoder passwords;

    public TokenResponse login(String username, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalidCredentials();
        }
        try {
            var authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, password));
            String subject = authentication.getName();
            String role = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .filter(authority -> authority.startsWith("ROLE_"))
                    .findFirst().orElseThrow();
            int version = ((AdminUserDetailsService.Principal) authentication.getPrincipal()).sessionVersion;
            Jwt access = tokens.createAccessToken(subject, role, version);
            Jwt refresh = tokens.createRefreshToken(subject, version);
            adminUsers.updateLastLogin(subject, LocalDateTime.now(ZoneOffset.UTC));
            sessions.create(refresh, tokens.refreshExpiration());
            return new TokenResponse(access.getTokenValue(), refresh.getTokenValue(), subject, role);
        } catch (BadCredentialsException | DisabledException exception) {
            throw invalidCredentials();
        }
    }

    public TokenResponse refresh(String rawToken) {
        Jwt previous = decodeRefreshToken(rawToken);
        var user = adminUsers.findByUsername(previous.getSubject());
        if (user == null || !Boolean.TRUE.equals(user.getEnabled())
                || !JwtTokenService.matchesVersion(previous, user.getSessionVersion())) {
            throw invalidRefreshToken();
        }
        Jwt access = tokens.createAccessToken(user.getUsername(), user.getRole(), user.getSessionVersion());
        Jwt next = tokens.createRefreshToken(user.getUsername(), user.getSessionVersion());
        if (!sessions.rotate(previous, next, tokens.refreshExpiration())) {
            throw invalidRefreshToken();
        }
        return new TokenResponse(access.getTokenValue(), next.getTokenValue(), user.getUsername(), user.getRole());
    }

    public void changePassword(Jwt access, String current, String replacement) {
        if (current == null || current.isBlank() || current.getBytes(StandardCharsets.UTF_8).length > 72
                || replacement == null || replacement.isBlank() || replacement.codePointCount(0, replacement.length()) < 12
                || replacement.getBytes(StandardCharsets.UTF_8).length > 72 || replacement.equals(current)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请检查密码长度，并使用与当前密码不同的新密码");
        }
        var user = adminUsers.findByUsername(access.getSubject());
        if (user == null || !Boolean.TRUE.equals(user.getEnabled()) || !"ROLE_ADMIN".equals(user.getRole())
                || !JwtTokenService.matchesVersion(access, user.getSessionVersion())) throw invalidCredentials();
        if (!passwords.matches(current, user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "当前密码不正确");
        }
        if (adminUsers.changePassword(user.getId(), user.getSessionVersion(), passwords.encode(replacement)) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "账号已更新，请重新登录");
        }
    }

    public void logout(String username, String rawToken) {
        Jwt refresh = decodeRefreshToken(rawToken);
        if (!username.equals(refresh.getSubject())) {
            throw invalidRefreshToken();
        }
        sessions.revoke(refresh);
    }

    private Jwt decodeRefreshToken(String rawToken) {
        try {
            return tokens.decodeRefreshToken(rawToken);
        } catch (JwtException exception) {
            throw invalidRefreshToken();
        }
    }

    private ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
    }

    private ResponseStatusException invalidRefreshToken() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "刷新令牌无效或已过期");
    }
}
