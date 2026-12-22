package com.quzhijie.server.features.passcodes.service;

import com.quzhijie.server.features.passcodes.PasscodeScope;
import com.quzhijie.server.features.passcodes.dto.AccessPasscode;
import com.quzhijie.server.features.passcodes.mapper.AccessPasscodeMapper;
import com.quzhijie.server.security.JwtTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccessPasscodeService {
    private final AccessPasscodeMapper mapper;
    private final PasswordEncoder passwords;
    private final JwtTokenService tokens;

    private Instant attemptWindow = Instant.EPOCH;
    private int attempts;

    private synchronized void limitAttempts() {
        Instant now = Instant.now();
        if (!now.isBefore(attemptWindow)) {
            attemptWindow = now.plusSeconds(60);
            attempts = 0;
        }
        if (++attempts > 30) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "尝试次数过多，请稍后再试");
        }
    }

    public List<AccessPasscode.Summary> list(PasscodeScope scope) {
        return mapper.list(scope.name());
    }

    public synchronized void create(PasscodeScope scope, AccessPasscode.Create draft) {
        if (draft.passcode().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "口令过长，请缩短后重试");
        }
        var secrets = mapper.secrets(scope.name());
        if (secrets.size() >= 20) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该分类最多保存 20 个口令");
        }
        if (secrets.stream().anyMatch(row -> passwords.matches(draft.passcode(), row.hash()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该分类已存在相同口令");
        }
        int hours = draft.validityHours() == null ? AccessPasscode.DEFAULT_HOURS : draft.validityHours();
        mapper.insert(UUID.randomUUID().toString(), scope.name(), draft.label().strip(),
                passwords.encode(draft.passcode()), hours);
    }

    public void updateValidity(PasscodeScope scope, String id, int hours) {
        if (mapper.updateValidity(scope.name(), id, hours) == 0 && mapper.version(scope.name(), id) == null) {
            throw missing();
        }
    }

    public void delete(PasscodeScope scope, String id) {
        if (mapper.delete(scope.name(), id) == 0) throw missing();
    }

    public Grant unlock(PasscodeScope scope, String passcode) {
        limitAttempts();
        if (passcode.getBytes(StandardCharsets.UTF_8).length <= 72) {
            for (var row : mapper.secrets(scope.name())) {
                if (passwords.matches(passcode, row.hash())) {
                    Duration lifetime = Duration.ofHours(row.validityHours());
                    var token = tokens.createPasscodeToken(scope.name(), row.id(), row.sessionVersion(), lifetime);
                    return new Grant(token.getTokenValue(), lifetime);
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "口令不正确");
    }

    public boolean allowed(PasscodeScope scope, String cookie) {
        if (cookie == null || cookie.isBlank() || cookie.length() > 4096) return false;
        try {
            var token = tokens.decodePasscodeToken(scope.name(), cookie);
            return JwtTokenService.matchesVersion(token, mapper.version(scope.name(), token.getSubject()));
        } catch (JwtException invalid) {
            return false;
        }
    }

    private ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "口令不存在");
    }

    public record Grant(String token, Duration lifetime) {}
}
