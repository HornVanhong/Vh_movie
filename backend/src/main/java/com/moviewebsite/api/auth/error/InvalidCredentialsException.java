package com.moviewebsite.api.auth.error;

/** Generic authentication failure exception that avoids user enumeration. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
