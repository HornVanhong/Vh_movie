package com.moviewebsite.api.catalogue.dto;

import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Publish, archive or restore (FR-035); the reason is trimmed before validation. */
public record UpdateCatalogueMovieStatusRequest(
        @NotNull(message = "status is required") CatalogueMovieStatus status,
        @NotBlank(message = "reason is required")
        @Size(max = 500, message = "reason must not exceed 500 characters")
        String reason,
        @NotNull(message = "version is required") Long version) {

    public UpdateCatalogueMovieStatusRequest {
        if (reason != null) {
            reason = reason.trim();
        }
    }
}
