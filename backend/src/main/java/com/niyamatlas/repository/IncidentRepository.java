package com.niyamatlas.repository;

import com.niyamatlas.model.Incident;
import com.niyamatlas.model.Status;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long>, JpaSpecificationExecutor<Incident> {

    // The entity graphs load reporter and assignee in the same query, which avoids N+1 selects on lists.
    @Override
    @EntityGraph(attributePaths = {"reporter", "assignee"})
    Page<Incident> findAll(Specification<Incident> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"reporter", "assignee"})
    Optional<Incident> findById(Long id);

    @EntityGraph(attributePaths = {"reporter", "assignee"})
    List<Incident> findTop200ByStatusInOrderByCreatedAtDesc(Collection<Status> statuses);

    @EntityGraph(attributePaths = {"reporter", "assignee"})
    List<Incident> findBySlaBreachedFalseAndStatusInAndResolveDeadlineBefore(Collection<Status> statuses, Instant before);

    long countBySlaBreachedTrue();

    @Query("select i.status, count(i) from Incident i group by i.status")
    List<Object[]> countByStatus();

    @Query("select i.priority, count(i) from Incident i group by i.priority")
    List<Object[]> countByPriority();

    @Query("select i.createdAt, i.resolvedAt, i.resolveDeadline from Incident i where i.resolvedAt is not null")
    List<Object[]> resolvedTimes();

    @Query("select i.assignee.name, i.status, count(i) from Incident i "
            + "where i.assignee is not null group by i.assignee.name, i.status")
    List<Object[]> workload();

    @Query("select i.createdAt from Incident i where i.createdAt >= :since")
    List<Instant> createdSince(@Param("since") Instant since);
}
