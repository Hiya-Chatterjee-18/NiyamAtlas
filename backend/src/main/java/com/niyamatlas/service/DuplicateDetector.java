package com.niyamatlas.service;

import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Finds likely duplicate incidents using Jaccard similarity on word sets:
 * similarity = shared words / all distinct words across both texts.
 */
@Component
public class DuplicateDetector {

    public static final double THRESHOLD = 0.4;

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "have", "has", "had", "are", "was", "were",
            "not", "but", "you", "your", "our", "can", "cannot", "when", "while", "after", "before", "into",
            "its", "it's", "they", "them", "there", "been", "being", "get", "gets", "getting", "since",
            "please", "issue", "problem", "again", "still", "also", "any", "all");

    public record Candidate(Long id, String text) {
    }

    public record Match(Long id, double similarity) {
    }

    public Optional<Match> findBest(String text, List<Candidate> candidates) {
        Set<String> words = tokens(text);
        if (words.isEmpty()) {
            return Optional.empty();
        }
        Match best = null;
        for (Candidate c : candidates) {
            double score = jaccard(words, tokens(c.text()));
            if (score >= THRESHOLD && (best == null || score > best.similarity())) {
                best = new Match(c.id(), score);
            }
        }
        return Optional.ofNullable(best);
    }

    static Set<String> tokens(String text) {
        Set<String> result = new HashSet<>();
        if (text == null) {
            return result;
        }
        for (String word : text.toLowerCase().split("[^a-z0-9]+")) {
            if (word.length() >= 3 && !STOP_WORDS.contains(word)) {
                result.add(word);
            }
        }
        return result;
    }

    static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        Set<String> shared = new HashSet<>(a);
        shared.retainAll(b);
        int union = a.size() + b.size() - shared.size();
        return (double) shared.size() / union;
    }
}
