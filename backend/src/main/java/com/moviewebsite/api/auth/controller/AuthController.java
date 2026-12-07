package com.moviewebsite.api.auth.controller;

import com.moviewebsite.api.auth.dto.LoginRequest;
import com.moviewebsite.api.auth.dto.RegisterRequest;
import com.moviewebsite.api.auth.error.InvalidCredentialsException;
import com.moviewebsite.api.auth.security.AuthCookieService;
import com.moviewebsite.api.auth.service.AuthService;
import com.moviewebsite.api.auth.service.AuthService.AuthSessionResult;
import com.moviewebsite.api.user.dto.UserProfileDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST endpoints for registration, cookie-based login, refresh rotation, logout, and CSRF priming. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthCookieService cookieService;

    public AuthController(AuthService authService, AuthCookieService cookieService) {
        this.authService = authService;
        this.cookieService = cookieService;
    }

    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf() {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/register")
    public ResponseEntity<UserProfileDto> register(@Valid @RequestBody RegisterRequest request) {
        UserProfileDto created = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/login")
    public ResponseEntity<UserProfileDto> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        AuthSessionResult result = authService.login(request, servletRequest.getRemoteAddr());
        cookieService.addAuthCookies(servletResponse, result.accessToken(), result.refreshToken());
        return ResponseEntity.ok(result.user());
    }

    @PostMapping("/refresh")
    public ResponseEntity<UserProfileDto> refresh(
            @CookieValue(name = AuthCookieService.REFRESH_COOKIE_NAME, required = false)
            String refreshToken,
            HttpServletResponse servletResponse) {
        try {
            AuthSessionResult result = authService.refresh(refreshToken);
            cookieService.addAuthCookies(servletResponse, result.accessToken(), result.refreshToken());
            return ResponseEntity.ok(result.user());
        } catch (InvalidCredentialsException ex) {
            cookieService.clearAuthCookies(servletResponse);
            throw ex;
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = AuthCookieService.REFRESH_COOKIE_NAME, required = false)
            String refreshToken,
            HttpServletResponse servletResponse) {
        authService.logout(refreshToken);
        cookieService.clearAuthCookies(servletResponse);
        return ResponseEntity.noContent().build();
    }
}
