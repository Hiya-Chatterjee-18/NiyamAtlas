package com.niyamatlas.service;

import com.niyamatlas.model.Priority;

import java.time.Duration;

/** How quickly each priority must get a first response and a resolution. */
public final class SlaPolicy {

    private SlaPolicy() {
    }

    public static Duration responseWindow(Priority priority) {
        return switch (priority) {
            case CRITICAL -> Duration.ofHours(1);
            case HIGH -> Duration.ofHours(2);
            case MEDIUM -> Duration.ofHours(4);
            case LOW -> Duration.ofHours(8);
        };
    }

    public static Duration resolveWindow(Priority priority) {
        return switch (priority) {
            case CRITICAL -> Duration.ofHours(4);
            case HIGH -> Duration.ofHours(8);
            case MEDIUM -> Duration.ofHours(24);
            case LOW -> Duration.ofHours(48);
        };
    }
}
