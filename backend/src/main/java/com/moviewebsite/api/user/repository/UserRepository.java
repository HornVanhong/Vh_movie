package com.moviewebsite.api.user.repository;

import com.moviewebsite.api.user.domain.UserAuthState;
import com.moviewebsite.api.user.domain.UserEntity;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
