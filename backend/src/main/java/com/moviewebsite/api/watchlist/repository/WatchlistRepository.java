package com.moviewebsite.api.watchlist.repository;

import com.moviewebsite.api.watchlist.domain.WatchlistItemEntity;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence repository for user-owned watchlist snapshots. */
public interface WatchlistRepository extends JpaRepository<WatchlistItemEntity, UUID> {

    boolean existsByUserIdAndTmdbMovieId(UUID userId, long tmdbMovieId);

    /**
     * The user's visible items, newest first: every TMDB item, and catalogue items whose entry is
     * {@code PUBLISHED} (FR-042). Totals count visible rows only.
     */
    @Query(
            value = """
                    SELECT w FROM WatchlistItemEntity w
                     WHERE w.user.id = :userId
                       AND (w.catalogueMovieId IS NULL OR EXISTS (
                            SELECT 1 FROM CatalogueMovieEntity c
                             WHERE c.id = w.catalogueMovieId
                               AND c.status = com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus.PUBLISHED))
                     ORDER BY w.createdAt DESC, w.id
                    """,
            countQuery = """
                    SELECT COUNT(w) FROM WatchlistItemEntity w
                     WHERE w.user.id = :userId
                       AND (w.catalogueMovieId IS NULL OR EXISTS (
                            SELECT 1 FROM CatalogueMovieEntity c
                             WHERE c.id = w.catalogueMovieId
                               AND c.status = com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus.PUBLISHED))
                    """)
    Page<WatchlistItemEntity> findVisibleByUserId(@Param("userId") UUID userId, Pageable pageable);

    boolean existsByUserIdAndCatalogueMovieId(UUID userId, UUID catalogueMovieId);

    /** Number of users with at least one saved movie (FR-018). */
    @Query("SELECT COUNT(DISTINCT w.user.id) FROM WatchlistItemEntity w")
    long countDistinctUsers();

    @Modifying
    long deleteByUserIdAndTmdbMovieId(UUID userId, long tmdbMovieId);

    @Modifying
    long deleteByUserIdAndCatalogueMovieId(UUID userId, UUID catalogueMovieId);
}
