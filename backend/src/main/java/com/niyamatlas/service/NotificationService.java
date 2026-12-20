package com.niyamatlas.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends notifications without slowing down the request that triggered them (@Async runs on another thread).
 * It only logs for now; swap the log line for an email or chat integration later.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    @Async
    public void notify(String recipientEmail, String message) {
        log.info("Notification to {}: {}", recipientEmail, message);
    }
}
