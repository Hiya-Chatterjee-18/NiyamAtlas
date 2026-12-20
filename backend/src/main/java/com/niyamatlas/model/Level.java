package com.niyamatlas.model;

/** Used for both impact (how many people are affected) and urgency (how soon it must be fixed). */
public enum Level {
    LOW, MEDIUM, HIGH;

    public int weight() {
        return ordinal() + 1;
    }
}
