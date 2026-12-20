package com.niyamatlas.security;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/** Remembers logged-out tokens in Redis until they would have expired anyway. */
@Service
public class TokenBlacklist {

    private static final String PREFIX = "niyamatlas:revoked:";

    private final StringRedisTemplate redis;

    public TokenBlacklist(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void revoke(String tokenId, long remainingMs) {
        if (remainingMs > 0) {
            redis.opsForValue().set(PREFIX + tokenId, "1", Duration.ofMillis(remainingMs));
        }
    }

    public boolean isRevoked(String tokenId) {
        return Boolean.TRUE.equals(redis.hasKey(PREFIX + tokenId));
    }
}
