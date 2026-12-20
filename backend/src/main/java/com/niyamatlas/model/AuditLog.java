package com.niyamatlas.model;

import jakarta.persistence.*;

import java.time.Instant;

/** One line of an incident's history: who did what, and when. */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false)
    private Incident incident;

    @Column(name = "actor_name", nullable = false, length = 100)
    private String actorName;

    @Column(nullable = false, length = 300)
    private String action;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public AuditLog() {
    }

    public AuditLog(Incident incident, String actorName, String action) {
        this.incident = incident;
        this.actorName = actorName;
        this.action = action;
    }

    public Long getId() { return id; }
    public Incident getIncident() { return incident; }
    public String getActorName() { return actorName; }
    public String getAction() { return action; }
    public Instant getCreatedAt() { return createdAt; }
}
