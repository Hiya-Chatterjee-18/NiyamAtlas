package com.niyamatlas.dto;

import com.niyamatlas.model.Incident;
import com.niyamatlas.model.Level;
import com.niyamatlas.model.Priority;
import com.niyamatlas.model.Status;

import java.time.Instant;

public record IncidentDto(
        Long id,
        String title,
        String description,
        String category,
        Level impact,
        Level urgency,
        Priority priority,
        Status status,
        UserDto reporter,
        UserDto assignee,
        Instant createdAt,
        Instant updatedAt,
        Instant responseDeadline,
        Instant resolveDeadline,
        Instant firstResponseAt,
        Instant resolvedAt,
        String rootCause,
        String resolutionNotes,
        Long duplicateOfId,
        boolean slaBreached) {

    public static IncidentDto from(Incident i) {
        return new IncidentDto(i.getId(), i.getTitle(), i.getDescription(), i.getCategory(),
                i.getImpact(), i.getUrgency(), i.getPriority(), i.getStatus(),
                UserDto.from(i.getReporter()), UserDto.from(i.getAssignee()),
                i.getCreatedAt(), i.getUpdatedAt(), i.getResponseDeadline(), i.getResolveDeadline(),
                i.getFirstResponseAt(), i.getResolvedAt(), i.getRootCause(), i.getResolutionNotes(),
                i.getDuplicateOfId(), i.isSlaBreached());
    }
}
