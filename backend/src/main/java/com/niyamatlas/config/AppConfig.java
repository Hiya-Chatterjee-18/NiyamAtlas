package com.niyamatlas.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on Redis caching, scheduled jobs (SLA monitor) and async notifications.
 *
 * The cache is only an optimisation, so if Redis is unreachable (or a free plan's limit is used up)
 * the app logs a warning and reads from MySQL instead of returning an error to the user.
 */
@Configuration
@EnableCaching
@EnableScheduling
@EnableAsync
public class AppConfig implements CachingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
                log.warn("Cache read failed for '{}', using the database instead: {}", cache.getName(), e.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException e, Cache cache, Object key, Object value) {
                log.warn("Cache write failed for '{}': {}", cache.getName(), e.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
                log.warn("Cache evict failed for '{}': {}", cache.getName(), e.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException e, Cache cache) {
                log.warn("Cache clear failed for '{}': {}", cache.getName(), e.getMessage());
            }
        };
    }
}
