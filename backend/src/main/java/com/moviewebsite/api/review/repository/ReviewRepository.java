package com.moviewebsite.api.review.repository;

import com.moviewebsite.api.review.domain.ReviewEntity;
import com.moviewebsite.api.review.domain.ReviewVisibility;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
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
            """)
    RatingAggregate summarizeByMovieId(@Param("tmdbMovieId") long tmdbMovieId);

    @Query(
            value = """
                    SELECT r FROM ReviewEntity r
                    JOIN FETCH r.user
                    WHERE r.tmdbMovieId = :tmdbMovieId
                    ORDER BY r.updatedAt DESC
                    """,
            countQuery = "SELECT COUNT(r) FROM ReviewEntity r WHERE r.tmdbMovieId = :tmdbMovieId")
    Page<ReviewEntity> findByTmdbMovieIdWithUserOrderByUpdatedAtDesc(
            @Param("tmdbMovieId") long tmdbMovieId, Pageable pageable);

    long countByVisibility(ReviewVisibility visibility);

    boolean existsByUserIdAndTmdbMovieId(UUID userId, long tmdbMovieId);

    @Query("SELECT r FROM ReviewEntity r JOIN FETCH r.user WHERE r.id = :id")
    Optional<ReviewEntity> findByIdWithUser(@Param("id") UUID id);
}
