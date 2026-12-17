package com.quzhijie.server.features.diary.controller;

import com.quzhijie.server.features.diary.dto.DiaryPasscode;
import com.quzhijie.server.features.diary.service.DiaryAccessService;
import com.quzhijie.server.security.JwtTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class DiaryAccessController {
    private final DiaryAccessService access;

    @Value("${app.auth.secure-cookie:false}")
    private boolean secureCookie;

    @PostMapping("/api/diary/unlock")
    public ResponseEntity<Void> unlock(@Valid @RequestBody DiaryPasscode.Unlock request, HttpServletRequest http) {
        var cookie = ResponseCookie.from(DiaryAccessService.COOKIE, access.unlock(request.passcode()))
                .httpOnly(true).sameSite("Strict").secure(http.isSecure() || secureCookie)
                .path("/api/diary").maxAge(JwtTokenService.DIARY_EXPIRATION).build();
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
    }

    @GetMapping("/api/admin/diary-passcodes")
    public List<DiaryPasscode.Summary> list() {
        return access.list();
    }

    @PostMapping("/api/admin/diary-passcodes")
    public ResponseEntity<Void> create(@Valid @RequestBody DiaryPasscode.Create draft) {
        access.create(draft);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/admin/diary-passcodes/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        access.delete(id.toString());
        return ResponseEntity.noContent().build();
    }
}
