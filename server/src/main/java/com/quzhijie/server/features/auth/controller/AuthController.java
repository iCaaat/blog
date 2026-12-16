package com.quzhijie.server.features.auth.controller;

import com.quzhijie.server.features.auth.dto.CurrentUserResponse;
import com.quzhijie.server.features.auth.dto.ChangePasswordRequest;
import com.quzhijie.server.features.auth.dto.LoginRequest;
import com.quzhijie.server.features.auth.dto.RefreshTokenRequest;
import com.quzhijie.server.features.auth.dto.TokenResponse;
import com.quzhijie.server.features.auth.service.AuthService;
import com.quzhijie.server.security.JwtTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {
    private static final String REFRESH_COOKIE = "blog_admin_refresh";
    private final AuthService authService;
    private final JwtTokenService tokens;
    @Value("${app.auth.secure-cookie:false}")
    private boolean secureCookie;

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        var session = authService.login(request.username(), request.password());
        if (request.remember()) return cookieSession(session, http);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO, http)).body(session);
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody(required = false) RefreshTokenRequest request,
                                                 @CookieValue(name = REFRESH_COOKIE, required = false) String cookie,
                                                 HttpServletRequest http) {
        if (request != null && request.refreshToken() != null) {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(authService.refresh(request.refreshToken()));
        }
        return cookieSession(authService.refresh(cookieToken(cookie, http)), http);
    }

    @PostMapping(path = "/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal Jwt jwt,
                                                @RequestBody ChangePasswordRequest request, HttpServletRequest http) {
        authService.changePassword(jwt, request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO, http)).build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(Authentication authentication,
                                       @Valid @RequestBody(required = false) RefreshTokenRequest request,
                                       @CookieValue(name = REFRESH_COOKIE, required = false) String cookie,
                                       HttpServletRequest http) {
        if (request != null && request.refreshToken() != null) {
            authService.logout(authentication.getName(), request.refreshToken());
            return ResponseEntity.noContent().build();
        }
        authService.logout(authentication.getName(), cookieToken(cookie, http));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO, http)).build();
    }

    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return new CurrentUserResponse(jwt.getSubject(), jwt.getClaimAsString("role"));
    }

    private ResponseEntity<TokenResponse> cookieSession(TokenResponse session, HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), tokens.refreshExpiration(), request))
                .body(new TokenResponse(session.accessToken(), null, session.username(), session.role()));
    }

    private String cookieToken(String cookie, HttpServletRequest request) {
        if (cookie == null || cookie.isBlank() || cookie.length() > 4096 || !"1".equals(request.getHeader("X-Blog-Session"))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        return cookie;
    }

    private String cookie(String value, Duration age, HttpServletRequest request) {
        return ResponseCookie.from(REFRESH_COOKIE, value).httpOnly(true).sameSite("Strict")
                .secure(request.isSecure() || secureCookie).path("/api/auth").maxAge(age).build().toString();
    }
}
