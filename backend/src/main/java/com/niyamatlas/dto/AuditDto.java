package com.niyamatlas.dto;

import java.time.Instant;

public record AuditDto(String actor, String action, Instant createdAt) {
}
