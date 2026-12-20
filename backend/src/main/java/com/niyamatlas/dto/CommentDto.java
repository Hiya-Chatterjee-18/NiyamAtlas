package com.niyamatlas.dto;

import com.niyamatlas.model.Role;

import java.time.Instant;

public record CommentDto(Long id, String author, Role authorRole, String text, Instant createdAt) {
}
