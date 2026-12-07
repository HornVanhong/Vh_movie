package com.moviewebsite.api.watchlist.repository;

import com.moviewebsite.api.watchlist.domain.WatchlistItemEntity;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;

/** Persistence repository for user-owned watchlist snapshots. */
public interface WatchlistRepository extends JpaRepository<WatchlistItemEntity, UUID> {

    boolean existsByUserIdAndTmdbMovieId(UUID userId, long tmdbMovieId);

    Page<WatchlistItemEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    @Modifying
    long deleteByUserIdAndTmdbMovieId(UUID userId, long tmdbMovieId);
}
