package com.moviewebsite.api.catalogue.error;

/** Field-level catalogue validation failure; mapped to {@code 400 VALIDATION_ERROR} with one field error. */
public class CatalogueFieldException extends RuntimeException {

    private final String field;

    public CatalogueFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
