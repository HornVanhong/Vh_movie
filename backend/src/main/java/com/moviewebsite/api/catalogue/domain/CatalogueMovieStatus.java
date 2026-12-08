package com.moviewebsite.api.catalogue.domain;

/** Publication status of a catalogue entry (PD-037, SPEC-007 §2.5). */
public enum CatalogueMovieStatus {
    DRAFT,
    PUBLISHED,
    ARCHIVED;

    /**
     * Allowed changes: DRAFT→PUBLISHED (publish), PUBLISHED→ARCHIVED (archive), ARCHIVED→PUBLISHED
     * (restore). Nothing ever returns to DRAFT, so DRAFT means "never published".
     */
    public boolean canChangeTo(CatalogueMovieStatus target) {
        return switch (this) {
            case DRAFT, ARCHIVED -> target == PUBLISHED;
            case PUBLISHED -> target == ARCHIVED;
        };
    }
}
