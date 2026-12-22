package com.quzhijie.server.features.passcodes.controller;

import com.quzhijie.server.features.passcodes.PasscodeScope;
import com.quzhijie.server.features.passcodes.service.AccessPasscodeService;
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
public class PasscodeAccessConfiguration implements WebMvcConfigurer {
    private final AccessPasscodeService passcodes;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        for (PasscodeScope scope : PasscodeScope.values()) {
            String path = scope.apiPath();
            registry.addInterceptor(new HandlerInterceptor() {
                @Override
                public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
                    if (request.getCookies() != null) {
                        for (Cookie cookie : request.getCookies()) {
                            if (scope.cookieName().equals(cookie.getName()) && passcodes.allowed(scope, cookie.getValue())) {
                                return true;
                            }
                        }
                    }
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, scope.unlockPrompt());
                }
            }).addPathPatterns(path, path + "/**").excludePathPatterns(path + "/unlock");
        }
    }
}
