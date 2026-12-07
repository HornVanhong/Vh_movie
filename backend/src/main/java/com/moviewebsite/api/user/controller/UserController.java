package com.moviewebsite.api.user.controller;

import com.moviewebsite.api.auth.error.InvalidCredentialsException;
import com.moviewebsite.api.auth.security.AuthenticatedUser;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.dto.UserProfileDto;
import com.moviewebsite.api.user.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated user profile endpoint. */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserRepository userRepository;

    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileDto> getCurrentUser(
            @AuthenticationPrincipal AuthenticatedUser principal) {
        if (principal == null) {
            throw new InvalidCredentialsException("Authentication required");
        }
        UserEntity user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new InvalidCredentialsException("Authentication required"));
        return ResponseEntity.ok(UserProfileDto.from(user));
    }
}
