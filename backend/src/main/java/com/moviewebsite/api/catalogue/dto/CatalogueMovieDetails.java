package com.moviewebsite.api.catalogue.dto;

import com.moviewebsite.api.catalogue.domain.CatalogueGenre;
import java.time.LocalDate;
import java.util.List;

/** Editable fields shared by create and update requests (FR-030, FR-032, FR-034). */
public interface CatalogueMovieDetails {

    String title();

    String overview();

    LocalDate releaseDate();

    Integer runtimeMinutes();

    List<CatalogueGenre> genres();

    String trailerUrl();

    /** Optional audit reason for create/edit (PD-040); never shown publicly. */
    String reason();

    static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
