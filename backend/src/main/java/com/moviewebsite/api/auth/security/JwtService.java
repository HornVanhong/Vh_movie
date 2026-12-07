package com.moviewebsite.api.auth.security;

import com.moviewebsite.api.config.AppSecurityProperties;
import com.moviewebsite.api.user.domain.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/** Issues and validates short-lived JWT access tokens and opaque rotating refresh tokens. */
@Service
public class JwtService {

    private static final String PLACEHOLDER_SECRET =
            "replace_with_at_least_32_char_random_jwt_signing_secret";

    private final SecretKey signingKey;
    private final long accessTtlMinutes;
    private final long refreshTtlDays;
    private final SecureRandom secureRandom = new SecureRandom();

    public JwtService(AppSecurityProperties properties) {
        String secret = properties.jwt().secret();
        if (secret == null || secret.isBlank() || PLACEHOLDER_SECRET.equals(secret.trim())) {
            throw new IllegalStateException("JWT_SECRET must be configured with at least 32 bytes");
        }
        byte[] keyBytes = secret.trim().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessTtlMinutes = properties.jwt().accessTtlMinutes();
        this.refreshTtlDays = properties.jwt().refreshTtlDays();
    }

    public String generateAccessToken(UUID userId, UserRole role) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(accessTtlMinutes, ChronoUnit.MINUTES);
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId.toString())
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey)
                .compact();
    }

    public AuthenticatedUser parseAccessToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String sub = claims.getSubject();
        String roleName = claims.get("role", String.class);
        if (sub == null || roleName == null) {
            throw new JwtException("Missing required JWT claims");
        }
        try {
            return new AuthenticatedUser(UUID.fromString(sub), UserRole.valueOf(roleName));
        } catch (IllegalArgumentException ex) {
            throw new JwtException("Invalid JWT claim format", ex);
        }
    }

    public String generateOpaqueRefreshToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashRefreshToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public Instant computeRefreshExpiry(Instant now) {
        return now.plus(refreshTtlDays, ChronoUnit.DAYS);
    }
}
