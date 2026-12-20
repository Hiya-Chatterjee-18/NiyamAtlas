package com.niyamatlas.dto;

import com.niyamatlas.model.Status;
import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull Status status) {
}
