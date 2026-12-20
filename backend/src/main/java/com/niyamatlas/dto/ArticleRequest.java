package com.niyamatlas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ArticleRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 80) String category,
        @NotBlank @Size(max = 4000) String content,
        @Size(max = 300) String tags) {
}
