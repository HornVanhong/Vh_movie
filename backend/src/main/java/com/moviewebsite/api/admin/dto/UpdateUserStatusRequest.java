package com.moviewebsite.api.admin.dto;

import com.moviewebsite.api.user.domain.UserStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Suspend or reactivate request (FR-020); the reason is trimmed before validation. */
public record UpdateUserStatusRequest(
        @NotNull(message = "status is required") UserStatus status,
        @NotBlank(message = "reason is required")
        @Size(max = 500, message = "reason must not exceed 500 characters")
        String reason) {

    public UpdateUserStatusRequest {
        if (reason != null) {
            reason = reason.trim();
        }
    }
}
