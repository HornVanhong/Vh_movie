package com.moviewebsite.api.catalogue.dto;

import com.moviewebsite.api.catalogue.domain.CatalogueGenre;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Replace an entry's details (FR-032); {@code version} is the version the admin last read (PD-041). */
public record CatalogueMovieUpdateRequest(
        @NotBlank(message = "title is required")
        @Size(max = 300, message = "title must not exceed 300 characters")
        String title,
        @Size(max = 2000, message = "overview must not exceed 2000 characters")
        String overview,
        LocalDate releaseDate,
        @Min(value = 1, message = "runtimeMinutes must be between 1 and 999")
        @Max(value = 999, message = "runtimeMinutes must be between 1 and 999")
        Integer runtimeMinutes,
        @Size(max = 5, message = "at most 5 genres are allowed")
        List<CatalogueGenre> genres,
        @Size(max = 2048, message = "trailerUrl must not exceed 2048 characters")
        String trailerUrl,
        @Size(max = 500, message = "reason must not exceed 500 characters")
        String reason,
        @NotNull(message = "version is required")
        Long version) implements CatalogueMovieDetails {

    public CatalogueMovieUpdateRequest {
        title = title == null ? null : title.trim();
        overview = CatalogueMovieDetails.trimToNull(overview);
        genres = genres == null ? List.of() : genres;
        reason = CatalogueMovieDetails.trimToNull(reason);
    }
}
