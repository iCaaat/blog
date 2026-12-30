package com.quzhijie.server.features.passcodes.controller;

import com.quzhijie.server.features.passcodes.PasscodeScope;
import com.quzhijie.server.features.passcodes.dto.AccessPasscode;
import com.quzhijie.server.features.passcodes.service.AccessPasscodeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class PasscodeUnlockController {
    private final AccessPasscodeService passcodes;

    @Value("${app.auth.secure-cookie:false}")
    private boolean secureCookie;

    @PostMapping("/api/{scope:diary|health|todo|steam}/unlock")
    public ResponseEntity<Void> unlock(@PathVariable String scope,
                                       @Valid @RequestBody AccessPasscode.Unlock request,
                                       HttpServletRequest http) {
        var target = PasscodeScope.fromPath(scope);
        var grant = passcodes.unlock(target, request.passcode());
        var cookie = ResponseCookie.from(target.cookieName(), grant.token())
                .httpOnly(true).sameSite("Strict").secure(http.isSecure() || secureCookie)
                .path(target.apiPath()).maxAge(grant.lifetime()).build();
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
    }
}
