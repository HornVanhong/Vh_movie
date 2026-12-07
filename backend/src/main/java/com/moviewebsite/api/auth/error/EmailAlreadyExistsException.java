package com.moviewebsite.api.auth.error;

/** Thrown when attempting to register with an already-registered normalized email. */
public class EmailAlreadyExistsException extends RuntimeException {

    public EmailAlreadyExistsException() {
        super("An account with this email already exists");
    }
}
