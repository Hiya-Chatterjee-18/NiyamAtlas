package com.niyamatlas.dto;

import com.niyamatlas.model.Role;
import jakarta.validation.constraints.NotNull;

public record RoleRequest(@NotNull Role role) {
}
