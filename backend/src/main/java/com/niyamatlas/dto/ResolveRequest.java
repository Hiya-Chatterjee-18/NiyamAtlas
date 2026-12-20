package com.niyamatlas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResolveRequest(
        @NotBlank @Size(max = 2000) String resolutionNotes,
        @Size(max = 1000) String rootCause) {
}
