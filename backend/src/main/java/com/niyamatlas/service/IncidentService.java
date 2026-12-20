package com.niyamatlas.service;

import com.niyamatlas.dto.*;
import com.niyamatlas.exception.BadRequestException;
import com.niyamatlas.exception.NotFoundException;
import com.niyamatlas.model.*;
import com.niyamatlas.repository.AuditLogRepository;
import com.niyamatlas.repository.CommentRepository;
import com.niyamatlas.repository.IncidentRepository;
import com.niyamatlas.repository.UserRepository;
import com.niyamatlas.security.AuthUser;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class IncidentService {

    private static final List<Status> ACTIVE = List.of(Status.OPEN, Status.ASSIGNED, Status.IN_PROGRESS);
    private static final int QUEUE_SIZE = 8;

    private final IncidentRepository incidents;
    private final UserRepository users;
    private final CommentRepository comments;
    private final AuditLogRepository audits;
    private final PriorityEngine priorityEngine;
    private final DuplicateDetector duplicateDetector;
    private final NotificationService notifications;

    public IncidentService(IncidentRepository incidents, UserRepository users, CommentRepository comments,
                           AuditLogRepository audits, PriorityEngine priorityEngine,
                           DuplicateDetector duplicateDetector, NotificationService notifications) {
        this.incidents = incidents;
        this.users = users;
        this.comments = comments;
        this.audits = audits;
        this.priorityEngine = priorityEngine;
        this.duplicateDetector = duplicateDetector;
        this.notifications = notifications;
    }

    // ------------------------------------------------------------------ reading

    public PageDto<IncidentDto> list(AuthUser viewer, Status status, Priority priority, boolean mine,
                                     String search, int page, int size) {
        Specification<Incident> spec = Specification.where(null);
        if (viewer.role() == Role.EMPLOYEE) {
            // Employees only ever see the incidents they reported.
            spec = spec.and((root, q, cb) -> cb.equal(root.get("reporter").get("id"), viewer.id()));
        } else if (mine) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("assignee").get("id"), viewer.id()));
        }
        if (status != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("status"), status));
        }
        if (priority != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("priority"), priority));
        }
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, q, cb) -> cb.or(
                    cb.like(cb.lower(root.get("title")), like),
                    cb.like(cb.lower(root.get("description")), like)));
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Incident> result = incidents.findAll(spec, pageable);
        List<IncidentDto> items = result.getContent().stream().map(IncidentDto::from).collect(Collectors.toList());
        return new PageDto<>(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    public IncidentDetailDto get(AuthUser viewer, Long id) {
        Incident incident = loadVisible(viewer, id);
        List<CommentDto> commentDtos = comments.findByIncidentIdOrderByCreatedAtAsc(id).stream()
                .map(this::toCommentDto).collect(Collectors.toList());
        List<AuditDto> history = audits.findByIncidentIdOrderByCreatedAtAsc(id).stream()
                .map(a -> new AuditDto(a.getActorName(), a.getAction(), a.getCreatedAt()))
                .collect(Collectors.toList());
        return new IncidentDetailDto(IncidentDto.from(incident), commentDtos, history,
                incident.getStatus().manualTransitions());
    }

    /**
     * The agent work queue. A PriorityQueue (a binary heap) always hands back the most urgent ticket first:
     * highest priority wins, and ties go to the earliest SLA deadline.
     */
    public List<IncidentDto> queue() {
        List<Incident> active = incidents.findTop200ByStatusInOrderByCreatedAtDesc(ACTIVE);
        PriorityQueue<Incident> heap = new PriorityQueue<>(
                Comparator.comparingInt((Incident i) -> -i.getPriority().rank())
                        .thenComparing(Incident::getResolveDeadline));
        heap.addAll(active);
        List<IncidentDto> top = new ArrayList<>();
        while (!heap.isEmpty() && top.size() < QUEUE_SIZE) {
            top.add(IncidentDto.from(heap.poll()));
        }
        return top;
    }

    // ------------------------------------------------------------------ writing

    @Transactional
    @CacheEvict(value = "analytics", allEntries = true)
    public IncidentDto create(AuthUser viewer, CreateIncidentRequest req) {
        User reporter = users.getReferenceById(viewer.id());
        String text = req.title() + " " + req.description();

        Incident incident = new Incident();
        incident.setTitle(req.title().trim());
        incident.setDescription(req.description().trim());
        incident.setCategory(req.category().trim());
        incident.setImpact(req.impact());
        incident.setUrgency(req.urgency());
        incident.setPriority(priorityEngine.calculate(req.impact(), req.urgency(), text));
        incident.setStatus(Status.OPEN);
        incident.setReporter(reporter);

        Instant now = Instant.now();
        incident.setCreatedAt(now);
        incident.setResponseDeadline(now.plus(SlaPolicy.responseWindow(incident.getPriority())));
        incident.setResolveDeadline(now.plus(SlaPolicy.resolveWindow(incident.getPriority())));

        List<DuplicateDetector.Candidate> candidates = incidents
                .findTop200ByStatusInOrderByCreatedAtDesc(ACTIVE).stream()
                .map(c -> new DuplicateDetector.Candidate(c.getId(), c.getTitle(), c.getDescription()))
                .collect(Collectors.toList());
        var duplicate = duplicateDetector.findBest(req.title(), req.description(), candidates);
        duplicate.ifPresent(m -> incident.setDuplicateOfId(m.id()));

        Incident saved = incidents.save(incident);
        String note = duplicate
                .map(m -> " (looks similar to #" + m.id() + ", " + Math.round(m.similarity() * 100) + "% match)")
                .orElse("");
        audit(saved, viewer.name(), "Reported the incident with " + saved.getPriority() + " priority" + note);
        return IncidentDto.from(saved);
    }

    @Transactional
    @CacheEvict(value = "analytics", allEntries = true)
    public IncidentDto assign(AuthUser viewer, Long id, Long agentId) {
        Incident incident = loadVisible(viewer, id);
        if (!incident.getStatus().isActive()) {
            throw new BadRequestException("Resolved or closed incidents can't be reassigned.");
        }
        if (viewer.role() == Role.AGENT && !viewer.id().equals(agentId)) {
            throw new AccessDeniedException("Agents can only assign incidents to themselves.");
        }
        User agent = users.findById(agentId).orElseThrow(() -> new NotFoundException("That agent does not exist."));
        if (agent.getRole() == Role.EMPLOYEE) {
            throw new BadRequestException("Incidents can only be assigned to agents or admins.");
        }
        incident.setAssignee(agent);
        if (incident.getStatus() == Status.OPEN) {
            incident.setStatus(Status.ASSIGNED);
        }
        if (incident.getFirstResponseAt() == null) {
            incident.setFirstResponseAt(Instant.now());
        }
        audit(incident, viewer.name(), "Assigned the incident to " + agent.getName());
        notifications.notify(agent.getEmail(), "You were assigned incident #" + id + ": " + incident.getTitle());
        return IncidentDto.from(incident);
    }

    @Transactional
    @CacheEvict(value = "analytics", allEntries = true)
    public IncidentDto updateStatus(AuthUser viewer, Long id, Status target) {
        Incident incident = loadVisible(viewer, id);
        requireWorker(viewer, incident);
        if (target == Status.RESOLVED) {
            throw new BadRequestException("Use the resolve form to mark an incident as resolved.");
        }
        Status current = incident.getStatus();
        if (!current.manualTransitions().contains(target)) {
            throw new BadRequestException("An incident can't move from " + current + " to " + target + ".");
        }
        if (current == Status.RESOLVED) {
            incident.setResolvedAt(null); // reopening
        }
        incident.setStatus(target);
        if (target == Status.IN_PROGRESS && incident.getFirstResponseAt() == null) {
            incident.setFirstResponseAt(Instant.now());
        }
        audit(incident, viewer.name(), "Changed status from " + current + " to " + target);
        return IncidentDto.from(incident);
    }

    @Transactional
    @CacheEvict(value = "analytics", allEntries = true)
    public IncidentDto resolve(AuthUser viewer, Long id, ResolveRequest req) {
        Incident incident = loadVisible(viewer, id);
        requireWorker(viewer, incident);
        if (!incident.getStatus().isActive()) {
            throw new BadRequestException("This incident is already resolved or closed.");
        }
        if (incident.getAssignee() == null) {
            throw new BadRequestException("Assign the incident to someone before resolving it.");
        }
        Instant now = Instant.now();
        incident.setStatus(Status.RESOLVED);
        incident.setResolvedAt(now);
        incident.setResolutionNotes(req.resolutionNotes().trim());
        incident.setRootCause(req.rootCause() == null || req.rootCause().isBlank() ? null : req.rootCause().trim());
        if (now.isAfter(incident.getResolveDeadline())) {
            incident.setSlaBreached(true);
        }
        audit(incident, viewer.name(), "Resolved the incident");
        notifications.notify(incident.getReporter().getEmail(),
                "Your incident #" + id + " was resolved: " + incident.getTitle());
        return IncidentDto.from(incident);
    }

    @Transactional
    public CommentDto addComment(AuthUser viewer, Long id, String text) {
        Incident incident = loadVisible(viewer, id);
        User author = users.getReferenceById(viewer.id());
        Comment saved = comments.save(new Comment(incident, author, text.trim()));
        return toCommentDto(saved);
    }

    /** Called every minute by SlaMonitor: flags active incidents whose resolution deadline has passed. */
    @Transactional
    @CacheEvict(value = "analytics", allEntries = true)
    public int markSlaBreaches() {
        List<Incident> late = incidents.findBySlaBreachedFalseAndStatusInAndResolveDeadlineBefore(ACTIVE, Instant.now());
        for (Incident incident : late) {
            incident.setSlaBreached(true);
            audit(incident, "System", "Resolution deadline passed (SLA breached)");
            if (incident.getAssignee() != null) {
                notifications.notify(incident.getAssignee().getEmail(),
                        "SLA breached on incident #" + incident.getId() + ": " + incident.getTitle());
            }
        }
        return late.size();
    }

    // ------------------------------------------------------------------ helpers

    private Incident loadVisible(AuthUser viewer, Long id) {
        Incident incident = incidents.findById(id).orElseThrow(() -> new NotFoundException("Incident not found."));
        if (viewer.role() == Role.EMPLOYEE && !incident.getReporter().getId().equals(viewer.id())) {
            throw new NotFoundException("Incident not found."); // do not reveal that it exists
        }
        return incident;
    }

    private void requireWorker(AuthUser viewer, Incident incident) {
        if (viewer.role() == Role.ADMIN) {
            return;
        }
        boolean isAssignee = incident.getAssignee() != null && incident.getAssignee().getId().equals(viewer.id());
        if (viewer.role() == Role.AGENT && isAssignee) {
            return;
        }
        throw new AccessDeniedException("Only the assigned agent or an admin can do that.");
    }

    private void audit(Incident incident, String actor, String action) {
        audits.save(new AuditLog(incident, actor, action));
    }

    private CommentDto toCommentDto(Comment c) {
        return new CommentDto(c.getId(), c.getAuthor().getName(), c.getAuthor().getRole(), c.getText(), c.getCreatedAt());
    }
}
