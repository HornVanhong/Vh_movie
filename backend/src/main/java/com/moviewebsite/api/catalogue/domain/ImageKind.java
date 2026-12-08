package com.moviewebsite.api.catalogue.domain;

import java.util.Locale;
import java.util.Optional;

/** Artwork slot of a catalogue entry; one image per kind (FR-033). */
public enum ImageKind {
    POSTER("poster"),
    BACKDROP("backdrop");

    private final String fieldName;

    ImageKind(String fieldName) {
        this.fieldName = fieldName;
    }

    /** Audit {@code changedFields} name and URL path segment. */
    public String fieldName() {
        return fieldName;
    }

    public static Optional<ImageKind> fromPath(String segment) {
        if (segment == null) {
            return Optional.empty();
        }
        String lower = segment.toLowerCase(Locale.ROOT);
        for (ImageKind kind : values()) {
            if (kind.fieldName.equals(lower)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
