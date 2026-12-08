package com.moviewebsite.api.auth.service;

import com.moviewebsite.api.common.util.EmailNormalizer;
import com.moviewebsite.api.auth.domain.RefreshTokenEntity;
import com.moviewebsite.api.auth.dto.LoginRequest;
import com.moviewebsite.api.auth.dto.RegisterRequest;
import com.moviewebsite.api.auth.error.EmailAlreadyExistsException;
import com.moviewebsite.api.auth.error.InvalidCredentialsException;
import com.moviewebsite.api.auth.repository.RefreshTokenRepository;
import com.moviewebsite.api.auth.security.JwtService;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.dto.UserProfileDto;
import com.moviewebsite.api.user.repository.UserRepository;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Coordinates registration, login authentication, refresh rotation, reuse detection, and logout. */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** Authenticated user profile paired with newly minted access and refresh tokens. */
    public record AuthSessionResult(
            UserProfileDto user,
            String accessToken,
            String refreshToken
    ) {}

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter loginRateLimiter;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            LoginRateLimiter loginRateLimiter) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginRateLimiter = loginRateLimiter;
    }

    @Transactional
    public UserProfileDto register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        String trimmedDisplayName = request.displayName().trim();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyExistsException();
        }

        Instant now = Instant.now();
        UserEntity user = new UserEntity(
                UUID.randomUUID(),
                normalizedEmail,
                trimmedDisplayName,
                passwordEncoder.encode(request.password()),
                UserRole.USER,
                UserStatus.ACTIVE,
                now,
                now);

        try {
            UserEntity saved = userRepository.save(user);
            return UserProfileDto.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new EmailAlreadyExistsException();
        }
    }

    @Transactional
    public AuthSessionResult login(LoginRequest request, String clientIp) {
        String normalizedEmail = normalizeEmail(request.email());
        loginRateLimiter.checkAllowed(clientIp, normalizedEmail);

        UserEntity user = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginRateLimiter.recordFailure(clientIp, normalizedEmail);
            throw new InvalidCredentialsException("Invalid email or password");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            loginRateLimiter.recordFailure(clientIp, normalizedEmail);
            throw new InvalidCredentialsException("Invalid email or password");
        }

        loginRateLimiter.reset(clientIp, normalizedEmail);
        return issueSession(user, UUID.randomUUID());
    }

    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public AuthSessionResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new InvalidCredentialsException("Refresh token missing");
        }

        String tokenHash = jwtService.hashRefreshToken(rawRefreshToken.trim());
        RefreshTokenEntity existing = refreshTokenRepository.findByTokenHashWithUser(tokenHash)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid refresh token"));

        Instant now = Instant.now();
        if (existing.getRevokedAt() != null) {
            // Replay of an already-rotated/revoked token invalidates the entire family.
            refreshTokenRepository.revokeActiveFamilyTokens(
                    existing.getUser().getId(), existing.getFamilyId(), now);
            log.warn("Refresh token reuse detected for familyId={}", existing.getFamilyId());
            throw new InvalidCredentialsException("Session is no longer valid");
        }

        if (!existing.getExpiresAt().isAfter(now)) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            throw new InvalidCredentialsException("Refresh token expired");
        }

        UserEntity user = existing.getUser();
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidCredentialsException("Account unavailable");
        }

        existing.setRevokedAt(now);
        refreshTokenRepository.save(existing);
        return issueSession(user, existing.getFamilyId());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String tokenHash = jwtService.hashRefreshToken(rawRefreshToken.trim());
        refreshTokenRepository.findByTokenHashWithUser(tokenHash).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(Instant.now());
                refreshTokenRepository.save(token);
            }
        });
    }

    private AuthSessionResult issueSession(UserEntity user, UUID familyId) {
        Instant now = Instant.now();
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getRole());
        String rawRefreshToken = jwtService.generateOpaqueRefreshToken();
        String refreshHash = jwtService.hashRefreshToken(rawRefreshToken);

        RefreshTokenEntity refreshEntity = new RefreshTokenEntity(
                UUID.randomUUID(),
                user,
                refreshHash,
                familyId,
                jwtService.computeRefreshExpiry(now),
                null,
                now);
        refreshTokenRepository.save(refreshEntity);

        return new AuthSessionResult(UserProfileDto.from(user), accessToken, rawRefreshToken);
    }

    private String normalizeEmail(String email) {
        return EmailNormalizer.normalize(email);
    }
}
