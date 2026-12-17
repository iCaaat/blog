package com.quzhijie.server.features.diary.controller;

import com.quzhijie.server.features.diary.service.DiaryAccessService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
@RequiredArgsConstructor
public class DiaryAccessConfiguration implements WebMvcConfigurer {
    private final DiaryAccessService access;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
                if (request.getCookies() != null) {
                    for (Cookie cookie : request.getCookies()) {
                        if (DiaryAccessService.COOKIE.equals(cookie.getName()) && access.allowed(cookie.getValue())) {
                            return true;
                        }
                    }
                }
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请输入日记口令");
            }
        }).addPathPatterns("/api/diary", "/api/diary/**").excludePathPatterns("/api/diary/unlock");
    }
}
