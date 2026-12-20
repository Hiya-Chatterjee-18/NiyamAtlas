package com.niyamatlas.model;

public enum Priority {
    LOW, MEDIUM, HIGH, CRITICAL;

    /** Higher rank means more important. */
    public int rank() {
        return ordinal();
    }
}
