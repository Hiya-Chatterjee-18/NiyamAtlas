package com.niyamatlas.service;

import com.niyamatlas.model.Level;
import com.niyamatlas.model.Priority;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PriorityEngineTest {

    private final PriorityEngine engine = new PriorityEngine();

    @Test
    void highImpactAndUrgencyIsCritical() {
        assertEquals(Priority.CRITICAL, engine.calculate(Level.HIGH, Level.HIGH, "Server room is hot"));
    }

    @Test
    void lowImpactAndUrgencyIsLow() {
        assertEquals(Priority.LOW, engine.calculate(Level.LOW, Level.LOW, "Printer paper jam"));
    }

    @Test
    void mediumImpactAndUrgencyIsMedium() {
        assertEquals(Priority.MEDIUM, engine.calculate(Level.MEDIUM, Level.MEDIUM, "Slow spreadsheet"));
    }

    @Test
    void highRiskKeywordRaisesPriority() {
        assertEquals(Priority.HIGH, engine.calculate(Level.MEDIUM, Level.MEDIUM, "Payment page errors"));
    }

    @Test
    void keywordMatchesWholeWordsOnly() {
        // "download" contains "down" but is not the word "down"
        assertEquals(Priority.MEDIUM, engine.calculate(Level.MEDIUM, Level.MEDIUM, "Cannot download report"));
    }

    @Test
    void slaWindowsShrinkAsPriorityRises() {
        assertEquals(Duration.ofHours(4), SlaPolicy.resolveWindow(Priority.CRITICAL));
        assertEquals(Duration.ofHours(48), SlaPolicy.resolveWindow(Priority.LOW));
        assertEquals(Duration.ofHours(1), SlaPolicy.responseWindow(Priority.CRITICAL));
    }
}
