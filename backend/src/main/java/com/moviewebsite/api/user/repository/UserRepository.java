package com.moviewebsite.api.user.repository;

import com.moviewebsite.api.user.domain.UserAuthState;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence repository for user accounts. */
public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    /** Current stored role and status; read on every authenticated request (FR-021). */
    @Query("SELECT u.role AS role, u.status AS status FROM UserEntity u WHERE u.id = :id")
    Optional<UserAuthState> findAuthStateById(@Param("id") UUID id);

    Optional<UserEntity> findByEmail(String email);

    long countByStatus(UserStatus status);

    long countByRole(UserRole role);

    boolean existsByEmail(String email);

    /** Row lock so concurrent admin status changes serialize (SPEC-006 §2.4). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserEntity u WHERE u.id = :id")
    Optional<UserEntity> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Admin search (FR-019). {@code pattern} is an already escaped, lower-cased {@code %…%} LIKE
     * pattern or null; each filter is optional. Fixed order: newest account first.
     */
    @Query(
            value = """
                    SELECT u FROM UserEntity u
                     WHERE (:pattern IS NULL
                            OR LOWER(u.email) LIKE :pattern ESCAPE '\\'
                            OR LOWER(u.displayName) LIKE :pattern ESCAPE '\\')
                       AND (:status IS NULL OR u.status = :status)
                       AND (:role IS NULL OR u.role = :role)
                     ORDER BY u.createdAt DESC, u.id
                    """,
            countQuery = """
                    SELECT COUNT(u) FROM UserEntity u
                     WHERE (:pattern IS NULL
                            OR LOWER(u.email) LIKE :pattern ESCAPE '\\'
                            OR LOWER(u.displayName) LIKE :pattern ESCAPE '\\')
                       AND (:status IS NULL OR u.status = :status)
                       AND (:role IS NULL OR u.role = :role)
                    """)
    Page<UserEntity> search(
            @Param("pattern") String pattern,
            @Param("status") UserStatus status,
            @Param("role") UserRole role,
            Pageable pageable);

    /** Conditional promotion used by the bootstrap; returns 1 only when the role actually changed (FR-017). */
    @Modifying
    @Query("UPDATE UserEntity u SET u.role = com.moviewebsite.api.user.domain.UserRole.ADMIN, u.updatedAt = :now"
            + " WHERE u.id = :id AND u.role = com.moviewebsite.api.user.domain.UserRole.USER")
    int promoteToAdminIfUser(@Param("id") UUID id, @Param("now") java.time.Instant now);
}
