package com.niyamatlas.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on Redis caching, scheduled jobs (SLA monitor) and async notifications. */
@Configuration
@EnableCaching
@EnableScheduling
@EnableAsync
public class AppConfig {
}
