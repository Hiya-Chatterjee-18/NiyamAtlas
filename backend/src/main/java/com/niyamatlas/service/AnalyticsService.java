package com.niyamatlas.service;

import com.niyamatlas.dto.AnalyticsDto;
import com.niyamatlas.model.Priority;
import com.niyamatlas.model.Status;
import com.niyamatlas.repository.IncidentRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class AnalyticsService {

    private final IncidentRepository incidents;

    public AnalyticsService(IncidentRepository incidents) {
        this.incidents = incidents;
    }

    /**
     * Runs a handful of GROUP BY queries. The result is cached in Redis for 60 seconds
     * and cleared whenever an incident changes, so repeated dashboard loads never touch MySQL.
     */
    @Cacheable(value = "analytics", key = "'summary'")
    @Transactional(readOnly = true)
    public AnalyticsDto summary() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (Status s : Status.values()) {
            byStatus.put(s.name(), 0L);
        }
        long total = 0;
        for (Object[] row : incidents.countByStatus()) {
            long count = (Long) row[1];
            byStatus.put(((Status) row[0]).name(), count);
            total += count;
        }
        long active = byStatus.get("OPEN") + byStatus.get("ASSIGNED") + byStatus.get("IN_PROGRESS");

        Map<String, Long> byPriority = new LinkedHashMap<>();
        for (Priority p : Priority.values()) {
            byPriority.put(p.name(), 0L);
        }
        for (Object[] row : incidents.countByPriority()) {
            byPriority.put(((Priority) row[0]).name(), (Long) row[1]);
        }

        long resolvedCount = 0;
        long onTime = 0;
        double totalHours = 0;
        for (Object[] row : incidents.resolvedTimes()) {
            Instant created = (Instant) row[0];
            Instant resolved = (Instant) row[1];
            Instant deadline = (Instant) row[2];
            resolvedCount++;
            totalHours += Duration.between(created, resolved).toMinutes() / 60.0;
            if (!resolved.isAfter(deadline)) {
                onTime++;
            }
        }
        double compliance = resolvedCount == 0 ? 100.0 : round1(onTime * 100.0 / resolvedCount);
        double avgHours = resolvedCount == 0 ? 0.0 : round1(totalHours / resolvedCount);

        return new AnalyticsDto(total, active, incidents.countBySlaBreachedTrue(), compliance, avgHours,
                byStatus, byPriority, workload(), trend());
    }

    private List<AnalyticsDto.WorkloadRow> workload() {
        Map<String, long[]> perAgent = new HashMap<>();
        for (Object[] row : incidents.workload()) {
            long[] counts = perAgent.computeIfAbsent((String) row[0], k -> new long[2]);
            if (((Status) row[1]).isActive()) {
                counts[0] += (Long) row[2];
            } else {
                counts[1] += (Long) row[2];
            }
        }
        List<AnalyticsDto.WorkloadRow> rows = new ArrayList<>();
        perAgent.forEach((agent, c) -> rows.add(new AnalyticsDto.WorkloadRow(agent, c[0], c[1])));
        rows.sort(Comparator.comparingLong(AnalyticsDto.WorkloadRow::active).reversed()
                .thenComparing(AnalyticsDto.WorkloadRow::agent));
        return rows;
    }

    private List<AnalyticsDto.TrendPoint> trend() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Map<LocalDate, Long> days = new LinkedHashMap<>();
        for (int d = 6; d >= 0; d--) {
            days.put(today.minusDays(d), 0L);
        }
        Instant since = today.minusDays(6).atStartOfDay(ZoneOffset.UTC).toInstant();
        for (Instant created : incidents.createdSince(since)) {
            days.merge(created.atZone(ZoneOffset.UTC).toLocalDate(), 1L, Long::sum);
        }
        List<AnalyticsDto.TrendPoint> points = new ArrayList<>();
        days.forEach((date, count) -> points.add(new AnalyticsDto.TrendPoint(date.toString(), count)));
        return points;
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
