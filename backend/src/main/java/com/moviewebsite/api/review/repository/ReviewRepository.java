package com.moviewebsite.api.review.repository;

import com.moviewebsite.api.review.domain.ReviewEntity;
import com.moviewebsite.api.review.domain.ReviewVisibility;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence repository for public & owned movie reviews and rating aggregates. */
public interface ReviewRepository extends JpaRepository<ReviewEntity, UUID> {

    interface RatingAggregate {
        long getReviewCount();

        Double getAverageRating();
    }

    @Query("""
            SELECT COUNT(r) AS reviewCount, AVG(r.rating) AS averageRating
              FROM ReviewEntity r
             WHERE r.tmdbMovieId = :tmdbMovieId
               AND r.visibility = com.moviewebsite.api.review.domain.ReviewVisibility.VISIBLE
            """)
    RatingAggregate summarizeByMovieId(@Param("tmdbMovieId") long tmdbMovieId);

    /**
     * Public list (FR-013, FR-025, FR-026): visible reviews plus the viewer's own hidden review.
     * A null {@code viewerId} compares as unknown, so anonymous viewers get visible reviews only.
     */
    @Query(
            value = """
                    SELECT r FROM ReviewEntity r
                    JOIN FETCH r.user
                    WHERE r.tmdbMovieId = :tmdbMovieId
                      AND (r.visibility = com.moviewebsite.api.review.domain.ReviewVisibility.VISIBLE OR r.user.id = :viewerId)
                    ORDER BY r.updatedAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(r) FROM ReviewEntity r
                    WHERE r.tmdbMovieId = :tmdbMovieId
                      AND (r.visibility = com.moviewebsite.api.review.domain.ReviewVisibility.VISIBLE OR r.user.id = :viewerId)
                    """)
    Page<ReviewEntity> findPublicPage(
            @Param("tmdbMovieId") long tmdbMovieId, @Param("viewerId") UUID viewerId, Pageable pageable);

    /** As {@link #summarizeByMovieId}, for a VH Movie catalogue entry (FR-041). */
    @Query("""
            SELECT COUNT(r) AS reviewCount, AVG(r.rating) AS averageRating
              FROM ReviewEntity r
             WHERE r.catalogueMovieId = :catalogueMovieId
               AND r.visibility = com.moviewebsite.api.review.domain.ReviewVisibility.VISIBLE
            """)
    RatingAggregate summarizeByCatalogueMovieId(@Param("catalogueMovieId") UUID catalogueMovieId);

    /** As {@link #findPublicPage}, for a VH Movie catalogue entry (FR-041, FR-025, FR-026). */
    @Query(
            value = """
                    SELECT r FROM ReviewEntity r
                    JOIN FETCH r.user
                    WHERE r.catalogueMovieId = :catalogueMovieId
                      AND (r.visibility = com.moviewebsite.api.review.domain.ReviewVisibility.VISIBLE OR r.user.id = :viewerId)
                    ORDER BY r.updatedAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(r) FROM ReviewEntity r
                    WHERE r.catalogueMovieId = :catalogueMovieId
                      AND (r.visibility = com.moviewebsite.api.review.domain.ReviewVisibility.VISIBLE OR r.user.id = :viewerId)
                    """)
    Page<ReviewEntity> findPublicPageByCatalogueMovieId(
            @Param("catalogueMovieId") UUID catalogueMovieId, @Param("viewerId") UUID viewerId, Pageable pageable);

    boolean existsByUserIdAndCatalogueMovieId(UUID userId, UUID catalogueMovieId);

    /** Row lock for moderation so concurrent hide/restore requests serialize (SPEC-006 §2.7). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ReviewEntity r JOIN FETCH r.user WHERE r.id = :id")
    Optional<ReviewEntity> findByIdForUpdate(@Param("id") UUID id);

    /** Admin moderation list (FR-022); each filter optional; most recently updated first. */
    @Query(
            value = """
                    SELECT r FROM ReviewEntity r
                    JOIN FETCH r.user u
                    WHERE (:visibility IS NULL OR r.visibility = :visibility)
                      AND (:tmdbMovieId IS NULL OR r.tmdbMovieId = :tmdbMovieId)
                      AND (:catalogueMovieId IS NULL OR r.catalogueMovieId = :catalogueMovieId)
                      AND (:authorId IS NULL OR u.id = :authorId)
                    ORDER BY r.updatedAt DESC, r.id
                    """,
            countQuery = """
                    SELECT COUNT(r) FROM ReviewEntity r
                    WHERE (:visibility IS NULL OR r.visibility = :visibility)
                      AND (:tmdbMovieId IS NULL OR r.tmdbMovieId = :tmdbMovieId)
                      AND (:catalogueMovieId IS NULL OR r.catalogueMovieId = :catalogueMovieId)
                      AND (:authorId IS NULL OR r.user.id = :authorId)
                    """)
    Page<ReviewEntity> adminSearch(
            @Param("visibility") ReviewVisibility visibility,
            @Param("tmdbMovieId") Long tmdbMovieId,
            @Param("catalogueMovieId") UUID catalogueMovieId,
            @Param("authorId") UUID authorId,
            Pageable pageable);

    long countByVisibility(ReviewVisibility visibility);

    boolean existsByUserIdAndTmdbMovieId(UUID userId, long tmdbMovieId);

    @Query("SELECT r FROM ReviewEntity r JOIN FETCH r.user WHERE r.id = :id")
    Optional<ReviewEntity> findByIdWithUser(@Param("id") UUID id);
}
