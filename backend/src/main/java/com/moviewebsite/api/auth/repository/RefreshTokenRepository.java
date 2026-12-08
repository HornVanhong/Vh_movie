package com.moviewebsite.api.auth.repository;

import com.moviewebsite.api.auth.domain.RefreshTokenEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence repository for DB-backed rotating refresh tokens. */
public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {

    @Query("SELECT rt FROM RefreshTokenEntity rt JOIN FETCH rt.user WHERE rt.tokenHash = :tokenHash")
    Optional<RefreshTokenEntity> findByTokenHashWithUser(@Param("tokenHash") String tokenHash);

    /** Revokes every active refresh token of a user, e.g. on suspension (FR-020). */
    @Modifying
    @Query("""
            UPDATE RefreshTokenEntity rt
               SET rt.revokedAt = :revokedAt
             WHERE rt.user.id = :userId
               AND rt.revokedAt IS NULL
            """)
    int revokeAllActiveForUser(@Param("userId") UUID userId, @Param("revokedAt") Instant revokedAt);

    @Modifying
    @Query("""
            UPDATE RefreshTokenEntity rt
               SET rt.revokedAt = :revokedAt
             WHERE rt.user.id = :userId
               AND rt.familyId = :familyId
               AND rt.revokedAt IS NULL
            """)
    int revokeActiveFamilyTokens(
            @Param("userId") UUID userId,
            @Param("familyId") UUID familyId,
            @Param("revokedAt") Instant revokedAt);
}
