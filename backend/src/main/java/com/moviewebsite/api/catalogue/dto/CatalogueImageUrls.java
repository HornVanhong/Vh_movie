package com.moviewebsite.api.catalogue.dto;

import java.util.UUID;

/** Same-origin image URLs, served through the Next.js {@code /api/v1} proxy (SPEC-007 §2.10). */
public final class CatalogueImageUrls {

    private CatalogueImageUrls() {}

    public static String of(UUID imageId) {
        return imageId == null ? null : "/api/v1/catalogue/images/" + imageId;
    }
}
