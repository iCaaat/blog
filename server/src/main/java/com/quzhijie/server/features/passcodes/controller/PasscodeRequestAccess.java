package com.quzhijie.server.features.passcodes.controller;

import com.quzhijie.server.features.passcodes.PasscodeScope;
import com.quzhijie.server.features.passcodes.service.AccessPasscodeService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

public final class PasscodeRequestAccess {
    private PasscodeRequestAccess() {}

    public static boolean allowed(HttpServletRequest request, PasscodeScope scope, AccessPasscodeService passcodes) {
        if (request.getCookies() == null) return false;
        for (Cookie cookie : request.getCookies()) {
            if (scope.cookieName().equals(cookie.getName()) && passcodes.allowed(scope, cookie.getValue())) return true;
        }
        return false;
    }
}
