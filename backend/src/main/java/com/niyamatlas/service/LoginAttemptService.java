package com.niyamatlas.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Blocks an email address for 15 minutes after 5 failed logins. The counters live in Redis.
 * If Redis is unreachable the throttle is skipped (fail open) so people can still sign in.
 */
@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);
    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final StringRedisTemplate redis;

    public LoginAttemptService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean isBlocked(String email) {
        try {
            String count = redis.opsForValue().get(key(email));
            return count != null && Integer.parseInt(count) >= MAX_FAILURES;
        } catch (RuntimeException e) {
            log.warn("Login throttle unavailable, skipping the check: {}", e.getMessage());
            return false;
        }
    }

    public void recordFailure(String email) {
        try {
            String key = key(email);
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redis.expire(key, WINDOW);
            }
        } catch (RuntimeException e) {
            log.warn("Could not record the failed login: {}", e.getMessage());
        }
    }

    public void reset(String email) {
        try {
            redis.delete(key(email));
        } catch (RuntimeException e) {
            log.warn("Could not reset the login counter: {}", e.getMessage());
        }
    }

    private String key(String email) {
        return "niyamatlas:login-failures:" + email.toLowerCase();
    }
}
