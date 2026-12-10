package com.quzhijie.server.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class JwtTokenConfiguration {
    @Bean
    JwtTokenService jwtTokenService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-expiration-minutes:15}") long accessMinutes,
            @Value("${app.jwt.refresh-expiration-days:7}") long refreshDays
    ) {
        return new JwtTokenService(secret, Duration.ofMinutes(accessMinutes), Duration.ofDays(refreshDays));
    }
}
