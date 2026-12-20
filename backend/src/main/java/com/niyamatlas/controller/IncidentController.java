package com.niyamatlas.controller;

import com.niyamatlas.dto.*;
import com.niyamatlas.model.Priority;
import com.niyamatlas.model.Status;
import com.niyamatlas.security.AuthUser;
import com.niyamatlas.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService service;

    public IncidentController(IncidentService service) {
        this.service = service;
    }

    @GetMapping
    public PageDto<IncidentDto> list(@AuthenticationPrincipal AuthUser viewer,
                                     @RequestParam(required = false) Status status,
                                     @RequestParam(required = false) Priority priority,
                                     @RequestParam(defaultValue = "false") boolean mine,
                                     @RequestParam(name = "q", required = false) String search,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "10") int size) {
        return service.list(viewer, status, priority, mine, search, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentDto create(@AuthenticationPrincipal AuthUser viewer, @Valid @RequestBody CreateIncidentRequest request) {
        return service.create(viewer, request);
    }

    @GetMapping("/queue")
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public List<IncidentDto> queue() {
        return service.queue();
    }

    @GetMapping("/{id}")
    public IncidentDetailDto get(@AuthenticationPrincipal AuthUser viewer, @PathVariable Long id) {
        return service.get(viewer, id);
    }

    @PutMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public IncidentDto assign(@AuthenticationPrincipal AuthUser viewer, @PathVariable Long id,
                              @Valid @RequestBody AssignRequest request) {
        return service.assign(viewer, id, request.agentId());
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public IncidentDto updateStatus(@AuthenticationPrincipal AuthUser viewer, @PathVariable Long id,
                                    @Valid @RequestBody StatusRequest request) {
        return service.updateStatus(viewer, id, request.status());
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public IncidentDto resolve(@AuthenticationPrincipal AuthUser viewer, @PathVariable Long id,
                               @Valid @RequestBody ResolveRequest request) {
        return service.resolve(viewer, id, request);
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentDto comment(@AuthenticationPrincipal AuthUser viewer, @PathVariable Long id,
                              @Valid @RequestBody CommentRequest request) {
        return service.addComment(viewer, id, request.text());
    }
}
