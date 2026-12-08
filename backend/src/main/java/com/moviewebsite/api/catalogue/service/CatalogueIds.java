package com.moviewebsite.api.catalogue.service;

import com.moviewebsite.api.catalogue.error.CatalogueMovieNotFoundException;
import java.util.UUID;
import java.util.function.Supplier;

/** Parses path IDs by hand so malformed IDs give the same 404 as unknown ones (SPEC-007 §2.3, A-5). */
public final class CatalogueIds {

    private CatalogueIds() {}

    public static UUID parseMovieId(String raw) {
        return parse(raw, CatalogueMovieNotFoundException::new);
    }

    public static UUID parse(String raw, Supplier<? extends RuntimeException> notFound) {
        if (raw == null || raw.length() != 36) {
            throw notFound.get();
        }
        try {
            UUID id = UUID.fromString(raw);
            if (!id.toString().equalsIgnoreCase(raw)) {
                throw notFound.get();
            }
            return id;
        } catch (IllegalArgumentException ex) {
            throw notFound.get();
        }
    }
}
