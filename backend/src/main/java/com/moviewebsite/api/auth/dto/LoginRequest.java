package com.moviewebsite.api.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request payload for {@code POST /api/v1/auth/login}. */
public record LoginRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Must be a valid email address")
        @Size(max = 255, message = "Email must not exceed 255 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 1, max = 128, message = "Password must not exceed 128 characters")
        String password
) {
    public LoginRequest {
        if (email != null) email = email.trim();
    }
}
