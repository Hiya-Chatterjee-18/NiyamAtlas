package com.niyamatlas.model;

import java.util.List;

public enum Status {
    OPEN, ASSIGNED, IN_PROGRESS, RESOLVED, CLOSED;

    public boolean isActive() {
        return this == OPEN || this == ASSIGNED || this == IN_PROGRESS;
    }

    /**
     * Status changes an agent can make from the status dropdown.
     * Assigning moves OPEN to ASSIGNED, and the resolve form moves an incident to RESOLVED.
     */
    public List<Status> manualTransitions() {
        return switch (this) {
            case OPEN, CLOSED -> List.of();
            case ASSIGNED -> List.of(IN_PROGRESS);
            case IN_PROGRESS -> List.of(ASSIGNED);
            case RESOLVED -> List.of(CLOSED, IN_PROGRESS);
        };
    }
}
