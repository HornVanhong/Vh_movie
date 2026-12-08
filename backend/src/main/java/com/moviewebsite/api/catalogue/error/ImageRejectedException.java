package com.moviewebsite.api.catalogue.error;

import org.springframework.http.HttpStatus;

/** An uploaded image failed an NFR-007 check; carries the API error code and HTTP status. */
public class ImageRejectedException extends RuntimeException {

    /** NFR-007 failure reasons in pipeline order (SPEC-007 §2.6). */
    public enum Reason {
        TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "Image must be at most 5 MB"),
        UNSUPPORTED_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_IMAGE_TYPE",
                "Only JPEG, PNG or WebP images are accepted"),
        TYPE_MISMATCH(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "IMAGE_TYPE_MISMATCH",
                "The file content does not match its declared image type"),
        DIMENSIONS_INVALID(HttpStatus.BAD_REQUEST, "IMAGE_DIMENSIONS_INVALID",
                "Image width and height must each be between 1 and 4096 pixels"),
        UNREADABLE(HttpStatus.BAD_REQUEST, "IMAGE_UNREADABLE", "The image could not be read"),
        PROCESSING_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE_PROCESSING_BUSY",
                "Image processing is busy; please try again shortly");

        private final HttpStatus status;
        private final String code;
        private final String message;

        Reason(HttpStatus status, String code, String message) {
            this.status = status;
            this.code = code;
            this.message = message;
        }

        public HttpStatus status() {
            return status;
        }

        public String code() {
            return code;
        }
    }

    private final Reason reason;

    public ImageRejectedException(Reason reason) {
        super(reason.message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
