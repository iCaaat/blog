package com.quzhijie.server.features.diary.service;

import com.quzhijie.server.features.diary.dto.DiaryPasscode;
import com.quzhijie.server.features.diary.mapper.DiaryPasscodeMapper;
import com.quzhijie.server.security.JwtTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DiaryAccessService {
    public static final String COOKIE = "blog_diary_access";
    private final DiaryPasscodeMapper mapper;
    private final PasswordEncoder passwords;
    private final JwtTokenService tokens;

    // A small, shared limit for this personal blog, independent of proxy IP headers.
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

    public List<DiaryPasscode.Summary> list() {
        return mapper.list();
    }

    public synchronized void create(DiaryPasscode.Create draft) {
        if (draft.passcode().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "口令过长，请缩短后重试");
        }
        var secrets = mapper.secrets();
        if (secrets.size() >= 20) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "最多保存 20 个口令");
        }
        if (secrets.stream().anyMatch(row -> passwords.matches(draft.passcode(), row.hash()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该口令已存在");
        }
        mapper.insert(UUID.randomUUID().toString(), draft.label().strip(), passwords.encode(draft.passcode()));
    }

    public void delete(String id) {
        if (mapper.delete(id) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "口令不存在");
    }

    public String unlock(String passcode) {
        limitAttempts();
        if (passcode.getBytes(StandardCharsets.UTF_8).length <= 72) {
            for (var row : mapper.secrets()) {
                if (passwords.matches(passcode, row.hash())) {
                    return tokens.createDiaryToken(row.id()).getTokenValue();
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "口令不正确");
    }

    public boolean allowed(String cookie) {
        if (cookie == null || cookie.isBlank() || cookie.length() > 4096) return false;
        try {
            return mapper.exists(tokens.decodeDiaryToken(cookie).getSubject()) > 0;
        } catch (JwtException invalid) {
            return false;
        }
    }
}
