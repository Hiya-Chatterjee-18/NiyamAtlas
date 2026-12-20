package com.niyamatlas.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DuplicateDetectorTest {

    private final DuplicateDetector detector = new DuplicateDetector();

    @Test
    void findsSimilarIncident() {
        var candidates = List.of(
                new DuplicateDetector.Candidate(1L, "Office printer paper jam on floor two", "The printer says jam"),
                new DuplicateDetector.Candidate(2L, "Checkout payment gateway returns 500 error", "Card payments fail"));
        var match = detector.findBest("Payment gateway 500 error at checkout", "Cards fail to pay", candidates);
        assertTrue(match.isPresent());
        assertEquals(2L, match.get().id());
        assertTrue(match.get().similarity() >= DuplicateDetector.THRESHOLD);
    }

    @Test
    void matchesOnTitleEvenWhenTheExistingDescriptionIsLong() {
        var longDescription = "Customers see a 500 error when paying by card. Started about two hours ago "
                + "and the support inbox is filling up with complaints from several regions.";
        var candidates = List.of(
                new DuplicateDetector.Candidate(7L, "Payment gateway returns 500 error at checkout", longDescription));
        var match = detector.findBest("Payment gateway 500 error at checkout",
                "Card payment fails with 500 at checkout", candidates);
        assertTrue(match.isPresent());
        assertEquals(7L, match.get().id());
    }

    @Test
    void ignoresUnrelatedIncidents() {
        var candidates = List.of(
                new DuplicateDetector.Candidate(1L, "Office printer paper jam on floor two", "The printer says jam"));
        assertTrue(detector.findBest("VPN disconnects every few minutes", "Drops while working from home", candidates).isEmpty());
    }

    @Test
    void handlesEmptyInput() {
        assertTrue(detector.findBest("", "",
                List.of(new DuplicateDetector.Candidate(1L, "anything here", "more words"))).isEmpty());
        assertTrue(detector.findBest("something", "else", List.of()).isEmpty());
    }

    @Test
    void jaccardIsSharedOverUnion() {
        var a = DuplicateDetector.tokens("alpha beta gamma");
        var b = DuplicateDetector.tokens("beta gamma delta");
        assertEquals(0.5, DuplicateDetector.jaccard(a, b), 1e-9);
    }
}
