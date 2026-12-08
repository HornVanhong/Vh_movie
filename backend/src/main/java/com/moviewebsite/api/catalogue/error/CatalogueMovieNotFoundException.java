package com.moviewebsite.api.catalogue.error;

/**
 * Unknown, malformed, or (for public callers) unpublished entry. One fixed message for every case,
 * never echoing the ID, so callers cannot tell them apart (FR-037, SPEC-007 §2.3).
 */
public class CatalogueMovieNotFoundException extends RuntimeException {

    public CatalogueMovieNotFoundException() {
        super("Movie not found");
    }
}
