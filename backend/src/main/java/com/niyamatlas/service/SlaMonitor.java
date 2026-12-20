package com.niyamatlas.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Background job: checks for missed SLA deadlines once a minute. */
@Component
public class SlaMonitor {

    private static final Logger log = LoggerFactory.getLogger(SlaMonitor.class);

    private final IncidentService incidentService;

    public SlaMonitor(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @Scheduled(initialDelay = 30_000, fixedDelay = 60_000)
    public void checkDeadlines() {
        try {
            int flagged = incidentService.markSlaBreaches();
            if (flagged > 0) {
                log.info("Flagged {} incident(s) as SLA breached", flagged);
            }
        } catch (RuntimeException e) {
            log.warn("SLA check failed: {}", e.getMessage());
        }
    }
}
