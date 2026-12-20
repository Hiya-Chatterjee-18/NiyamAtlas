package com.niyamatlas.dto;

import com.niyamatlas.model.Status;

import java.util.List;

public record IncidentDetailDto(
        IncidentDto incident,
        List<CommentDto> comments,
        List<AuditDto> history,
        List<Status> allowedStatuses) {
}
