package com.moviewebsite.api.admin.error;

/** Admin action refused because of the target's current state; mapped to {@code 409} with {@link #getCode()}. */
public class AdminConflictException extends RuntimeException {

    private final String code;

    public AdminConflictException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
