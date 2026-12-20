package com.niyamatlas.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/** Blocks an email address for 15 minutes after 5 failed logins. The counters live in Redis. */
@Service
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final StringRedisTemplate redis;

    public LoginAttemptService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean isBlocked(String email) {
        String count = redis.opsForValue().get(key(email));
        return count != null && Integer.parseInt(count) >= MAX_FAILURES;
    }

    public void recordFailure(String email) {
        String key = key(email);
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redis.expire(key, WINDOW);
        }
    }

    public void reset(String email) {
        redis.delete(key(email));
    }

    private String key(String email) {
        return "niyamatlas:login-failures:" + email.toLowerCase();
    }
}
