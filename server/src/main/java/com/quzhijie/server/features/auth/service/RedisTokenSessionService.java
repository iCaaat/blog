package com.quzhijie.server.features.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RedisTokenSessionService {
    private static final RedisScript<Long> ROTATE_SESSION = RedisScript.of("""
            if redis.call('GET', KEYS[1]) ~= ARGV[1] then
                return 0
            end
            redis.call('SET', KEYS[2], ARGV[1], 'PX', ARGV[2])
            return redis.call('DEL', KEYS[1])
            """, Long.class);

    private final StringRedisTemplate redis;

    public void create(Jwt refreshToken, Duration lifetime) {
        redis.opsForValue().set(key(refreshToken), refreshToken.getSubject(), lifetime);
    }

    public boolean rotate(Jwt previous, Jwt next, Duration lifetime) {
        Long removed = redis.execute(ROTATE_SESSION, List.of(key(previous), key(next)),
                previous.getSubject(), Long.toString(lifetime.toMillis()));
        return Long.valueOf(1).equals(removed);
    }

    public void revoke(Jwt refreshToken) {
        redis.delete(key(refreshToken));
    }

    private String key(Jwt token) {
        // 轮换脚本涉及两个键，使用相同的 Redis Cluster 哈希标签。
        return "blog:auth:{refresh}:" + token.getId();
    }
}
