package com.niyamatlas.service;

import com.niyamatlas.model.Level;
import com.niyamatlas.model.Priority;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Decides an incident's priority automatically.
 * score = impact (1-3) x urgency (1-3), plus 2 if the text mentions a high-risk keyword.
 * 9 or more is CRITICAL, 6 or more is HIGH, 3 or more is MEDIUM, anything lower is LOW.
 */
@Component
public class PriorityEngine {

    private static final Pattern HIGH_RISK = Pattern.compile(
            "\\b(outage|down|breach|data loss|security|production|payment|ransomware)\\b",
            Pattern.CASE_INSENSITIVE);

    public Priority calculate(Level impact, Level urgency, String text) {
        int score = impact.weight() * urgency.weight();
        if (text != null && HIGH_RISK.matcher(text).find()) {
            score += 2;
        }
        if (score >= 9) return Priority.CRITICAL;
        if (score >= 6) return Priority.HIGH;
        if (score >= 3) return Priority.MEDIUM;
        return Priority.LOW;
    }
}
