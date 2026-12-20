package com.niyamatlas.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/** Serializable because the dashboard summary is cached in Redis. */
public record AnalyticsDto(
        long total,
        long active,
        long breached,
        double slaCompliancePercent,
        double avgResolutionHours,
        Map<String, Long> byStatus,
        Map<String, Long> byPriority,
        List<WorkloadRow> workload,
        List<TrendPoint> trend) implements Serializable {

    public record WorkloadRow(String agent, long active, long done) implements Serializable {
    }

    public record TrendPoint(String date, long count) implements Serializable {
    }
}
