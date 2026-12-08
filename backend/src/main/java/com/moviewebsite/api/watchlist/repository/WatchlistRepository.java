package com.moviewebsite.api.watchlist.repository;

import com.moviewebsite.api.watchlist.domain.WatchlistItemEntity;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Persistence repository for user-owned watchlist snapshots. */
public interface WatchlistRepository extends JpaRepository<WatchlistItemEntity, UUID> {

    boolean existsByUserIdAndTmdbMovieId(UUID userId, long tmdbMovieId);

    Page<WatchlistItemEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    /** Number of users with at least one saved movie (FR-018). */
    @Query("SELECT COUNT(DISTINCT w.user.id) FROM WatchlistItemEntity w")
    long countDistinctUsers();

    @Modifying
    long deleteByUserIdAndTmdbMovieId(UUID userId, long tmdbMovieId);
}
