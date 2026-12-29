package com.quzhijie.server.features.todo.controller;

import com.quzhijie.server.features.todo.dto.TodoSnapshot;
import com.quzhijie.server.features.todo.service.TodoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users/{userId}/sync")
public class TodoSyncController {
    private static final Pattern BEARER = Pattern.compile("^Bearer ([\\x21-\\x7e]{1,2048})$", Pattern.CASE_INSENSITIVE);
    private static final int AUTH_FAILURE_LIMIT = 30;

    private final TodoService todo;
    private final Map<String, FailureBucket> failures = new LinkedHashMap<>();

    @GetMapping
    public TodoSnapshot.ProtocolResponse read(@PathVariable String userId,
                                              HttpServletRequest request,
                                              HttpServletResponse response) {
        applySecurityHeaders(response);
        String token = extractToken(request, response);
        try {
            return todo.protocolRead(userId, token);
        } catch (ResponseStatusException ex) {
            if (ex.getStatusCode().value() == 401) {
                recordFailure(request.getRemoteAddr());
                response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            }
            throw ex;
        }
    }

    @PutMapping
    public TodoSnapshot.ProtocolResponse write(@PathVariable String userId,
                                               @Valid @RequestBody TodoSnapshot.ProtocolWriteRequest body,
                                               HttpServletRequest request,
                                               HttpServletResponse response) {
        applySecurityHeaders(response);
        String token = extractToken(request, response);
        try {
            return todo.protocolWrite(userId, token, body);
        } catch (ResponseStatusException ex) {
            if (ex.getStatusCode().value() == 401) {
                recordFailure(request.getRemoteAddr());
                response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            }
            throw ex;
        }
    }

    private String extractToken(HttpServletRequest request, HttpServletResponse response) {
        String address = request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
        if (isBlocked(address)) {
            response.setHeader(HttpHeaders.RETRY_AFTER, "60");
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many authentication failures; retry later");
        }
        String auth = request.getHeader(HttpHeaders.AUTHORIZATION);
        var matcher = BEARER.matcher(auth == null ? "" : auth);
        if (!matcher.matches()) {
            recordFailure(address);
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication failed");
        }
        return matcher.group(1);
    }

    private static void applySecurityHeaders(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
    }

    private synchronized boolean isBlocked(String address) {
        FailureBucket bucket = failures.get(address);
        if (bucket == null) return false;
        if (Instant.now().isAfter(bucket.expiresAt)) {
            failures.remove(address);
            return false;
        }
        return bucket.count >= AUTH_FAILURE_LIMIT;
    }

    private synchronized void recordFailure(String address) {
        String key = address == null ? "unknown" : address;
        if (failures.size() >= 4096) {
            var first = failures.keySet().iterator();
            if (first.hasNext()) {
                first.next();
                first.remove();
            }
        }
        Instant now = Instant.now();
        FailureBucket old = failures.get(key);
        if (old == null || now.isAfter(old.expiresAt)) {
            failures.put(key, new FailureBucket(1, now.plusSeconds(60)));
        } else {
            failures.put(key, new FailureBucket(old.count + 1, old.expiresAt));
        }
    }

    private record FailureBucket(int count, Instant expiresAt) {}
}
