package com.moviewebsite.api.common.dto;

import java.time.Instant;
import java.util.List;

/** Standardized API error payload returned by exception handlers and security filters. */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        List<FieldErrorDetail> fieldErrors
) {
    /** Single field-level validation failure detail. */
    public record FieldErrorDetail(String field, String message) {}

    public static ErrorResponse of(int status, String code, String message, String path) {
        return new ErrorResponse(Instant.now(), status, code, message, path, List.of());
    }

    public static ErrorResponse validation(
            int status, String code, String message, String path, List<FieldErrorDetail> fieldErrors) {
        return new ErrorResponse(Instant.now(), status, code, message, path, fieldErrors);
    }
}
