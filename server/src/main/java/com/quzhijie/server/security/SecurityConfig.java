package com.quzhijie.server.security;

import com.quzhijie.server.features.auth.mapper.AdminUserMapper;
import com.quzhijie.server.features.passcodes.PasscodeScope;
import com.quzhijie.server.features.passcodes.controller.PasscodeRequestAccess;
import com.quzhijie.server.features.passcodes.service.AccessPasscodeService;
import org.springframework.security.oauth2.jwt.BadJwtException;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.List;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService users, PasswordEncoder passwordEncoder) {
        var provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    @Order(1)
    SecurityFilterChain todoSyncFilterChain(HttpSecurity http) throws Exception {
        // Todo desktop sync uses its own opaque Bearer token verified in TodoSyncController.
        return http
                .securityMatcher("/api/v1/users/*/sync")
                .csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtTokenService tokens, AdminUserMapper users,
                                            AccessPasscodeService passcodes) throws Exception {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(
                jwt -> List.of(new SimpleGrantedAuthority(jwt.getClaimAsString("role"))));
        AuthorizationManager<RequestAuthorizationContext> healthMedicineAccess = (authentication, context) ->
                new AuthorizationDecision(PasscodeRequestAccess.allowed(context.getRequest(), PasscodeScope.HEALTH, passcodes));

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/posts", "/api/posts/*", "/api/post-categories", "/api/post-stats", "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/posts", "/api/posts/*", "/api/post-categories", "/api/post-stats", "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/posts/*/images/*").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/posts/*/images/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/resources", "/api/resources/*/icon").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/resources", "/api/resources/*/icon").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/diary", "/api/diary/*", "/api/diary/*/images/*").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/diary", "/api/diary/*", "/api/diary/*/images/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/diary/unlock").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/health/medications", "/api/health/status").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/health/medications", "/api/health/status").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/health/medicines", "/api/health/medicines/*/attachments/*")
                                .access(healthMedicineAccess)
                        .requestMatchers(HttpMethod.HEAD, "/api/health/medicines", "/api/health/medicines/*/attachments/*")
                                .access(healthMedicineAccess)
                        .requestMatchers(HttpMethod.PUT, "/api/health/medications/*", "/api/health/abnormalities/*",
                                "/api/health/measurements/*").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/api/health/medications/*", "/api/health/abnormalities/*",
                                "/api/health/measurements/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/health/unlock").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/todo/snapshot").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/todo/snapshot").permitAll()
                        .requestMatchers(HttpMethod.PUT, "/api/todo/snapshot").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/todo/unlock").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/steam/account", "/api/steam/search", "/api/steam/featured", "/api/steam/apps/*", "/api/steam/watchlist").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/steam/account", "/api/steam/search", "/api/steam/featured", "/api/steam/apps/*", "/api/steam/watchlist").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/steam/unlock", "/api/steam/account/refresh", "/api/steam/watchlist", "/api/steam/watchlist/refresh").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/api/steam/watchlist/*").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/api/steam/watchlist/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/files/*/download", "/api/files/*/preview").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/files/*/download", "/api/files/*/preview").permitAll()
                        .requestMatchers("/api/admin/**", "/api/auth/password").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(jwt -> jwt
                        .decoder(value -> {
                            var access = tokens.decodeAccessToken(value);
                            var version = users.activeVersion(access.getSubject(), access.getClaimAsString("role"));
                            if (!JwtTokenService.matchesVersion(access, version)) throw new BadJwtException("登录已失效");
                            return access;
                        })
                        .jwtAuthenticationConverter(converter)))
                .build();
    }
}
