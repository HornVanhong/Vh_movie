package com.moviewebsite.api.catalogue.error;

/** Unknown, replaced, or not visible image (FR-043); fixed message. */
public class CatalogueImageNotFoundException extends RuntimeException {

    public CatalogueImageNotFoundException() {
        super("Image not found");
    }
}
