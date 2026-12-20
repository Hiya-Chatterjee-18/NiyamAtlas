package com.niyamatlas.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DuplicateDetectorTest {

    private final DuplicateDetector detector = new DuplicateDetector();

    @Test
    void findsSimilarIncident() {
        var candidates = List.of(
                new DuplicateDetector.Candidate(1L, "Office printer paper jam on floor two"),
                new DuplicateDetector.Candidate(2L, "Checkout payment gateway returns 500 error"));
        var match = detector.findBest("Payment gateway 500 error at checkout", candidates);
        assertTrue(match.isPresent());
        assertEquals(2L, match.get().id());
        assertTrue(match.get().similarity() >= DuplicateDetector.THRESHOLD);
    }

    @Test
    void ignoresUnrelatedIncidents() {
        var candidates = List.of(new DuplicateDetector.Candidate(1L, "Office printer paper jam on floor two"));
        assertTrue(detector.findBest("VPN disconnects every few minutes", candidates).isEmpty());
    }

    @Test
    void handlesEmptyInput() {
        assertTrue(detector.findBest("", List.of(new DuplicateDetector.Candidate(1L, "anything here"))).isEmpty());
        assertTrue(detector.findBest("something", List.of()).isEmpty());
    }

    @Test
    void jaccardIsSharedOverUnion() {
        var a = DuplicateDetector.tokens("alpha beta gamma");
        var b = DuplicateDetector.tokens("beta gamma delta");
        assertEquals(0.5, DuplicateDetector.jaccard(a, b), 1e-9);
    }
}
