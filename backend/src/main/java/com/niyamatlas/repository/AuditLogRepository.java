package com.niyamatlas.repository;

import com.niyamatlas.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByIncidentIdOrderByCreatedAtAsc(Long incidentId);
}
