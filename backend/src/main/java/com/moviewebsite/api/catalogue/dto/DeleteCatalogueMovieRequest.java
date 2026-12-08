package com.moviewebsite.api.catalogue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Permanently delete a never-published draft (FR-036). */
public record DeleteCatalogueMovieRequest(
        @NotBlank(message = "reason is required")
        @Size(max = 500, message = "reason must not exceed 500 characters")
        String reason) {

    public DeleteCatalogueMovieRequest {
        if (reason != null) {
            reason = reason.trim();
        }
    }
}
