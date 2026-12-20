package com.niyamatlas.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Remembers logged-out tokens in Redis until they would have expired anyway.
 *
 * Design choice: if Redis is unreachable, requests are still allowed (fail open) so the whole app does not
 * go down with it. The only effect is that a token signed out during the outage keeps working until it expires.
 */
@Service
public class TokenBlacklist {

    private static final Logger log = LoggerFactory.getLogger(TokenBlacklist.class);
    private static final String PREFIX = "niyamatlas:revoked:";

    private final StringRedisTemplate redis;

    public TokenBlacklist(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void revoke(String tokenId, long remainingMs) {
        if (remainingMs <= 0) {
            return;
        }
        try {
            redis.opsForValue().set(PREFIX + tokenId, "1", Duration.ofMillis(remainingMs));
        } catch (RuntimeException e) {
            log.warn("Could not record the sign-out in Redis: {}", e.getMessage());
        }
    }

    public boolean isRevoked(String tokenId) {
        try {
            return Boolean.TRUE.equals(redis.hasKey(PREFIX + tokenId));
        } catch (RuntimeException e) {
            log.warn("Could not check the token blacklist, allowing the request: {}", e.getMessage());
            return false;
        }
    }
}
