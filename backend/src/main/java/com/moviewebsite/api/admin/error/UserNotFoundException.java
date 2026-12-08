package com.moviewebsite.api.admin.error;

/** Target user does not exist; mapped to {@code 404 USER_NOT_FOUND}. */
public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException() {
        super("User not found");
    }
}
