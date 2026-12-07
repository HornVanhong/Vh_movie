package com.moviewebsite.api.movie.error;

/** Thrown when a movie endpoint receives an invalid parameter or unsupported enum value. */
public class InvalidMovieRequestException extends RuntimeException {

    private final String code;

    public InvalidMovieRequestException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
