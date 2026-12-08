package com.moviewebsite.api.catalogue.repository;

import com.moviewebsite.api.catalogue.domain.CatalogueMovieEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Catalogue entries (SPEC-007). Literal title matching uses {@code LikePatterns} with {@code \} escape. */
public interface CatalogueMovieRepository extends JpaRepository<CatalogueMovieEntity, UUID> {

    /** Row lock so concurrent edits, uploads and status changes serialize (SPEC-007 §2.4). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM CatalogueMovieEntity m WHERE m.id = :id")
    Optional<CatalogueMovieEntity> findByIdForUpdate(@Param("id") UUID id);

    /** Admin list (FR-031): every status, optional literal title match and status, newest updated first. */
    @Query(
            value = """
                    SELECT m FROM CatalogueMovieEntity m
                     WHERE (:pattern IS NULL OR LOWER(m.title) LIKE :pattern ESCAPE '\\')
                       AND (:status IS NULL OR m.status = :status)
                     ORDER BY m.updatedAt DESC, m.id
                    """,
            countQuery = """
                    SELECT COUNT(m) FROM CatalogueMovieEntity m
                     WHERE (:pattern IS NULL OR LOWER(m.title) LIKE :pattern ESCAPE '\\')
                       AND (:status IS NULL OR m.status = :status)
                    """)
    Page<CatalogueMovieEntity> adminSearch(
            @Param("pattern") String pattern, @Param("status") CatalogueMovieStatus status, Pageable pageable);

    /** Homepage list (FR-038): published only, most recently published first. */
    @Query("""
            SELECT m FROM CatalogueMovieEntity m
             WHERE m.status = com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus.PUBLISHED
             ORDER BY m.publishedAt DESC, m.id
            """)
    List<CatalogueMovieEntity> findPublished(Pageable pageable);

    /** Search block (FR-039): published, literal case-insensitive title match. */
    @Query("""
            SELECT m FROM CatalogueMovieEntity m
             WHERE m.status = com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus.PUBLISHED
               AND LOWER(m.title) LIKE :pattern ESCAPE '\\'
             ORDER BY m.publishedAt DESC, m.id
            """)
    List<CatalogueMovieEntity> searchPublished(@Param("pattern") String pattern, Pageable pageable);

    /** As {@link #searchPublished}, released in {@code year}; undated entries never match (OQ-FRD-032). */
    @Query("""
            SELECT m FROM CatalogueMovieEntity m
             WHERE m.status = com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus.PUBLISHED
               AND LOWER(m.title) LIKE :pattern ESCAPE '\\'
               AND EXTRACT(YEAR FROM m.releaseDate) = :year
             ORDER BY m.publishedAt DESC, m.id
            """)
    List<CatalogueMovieEntity> searchPublishedInYear(
            @Param("pattern") String pattern, @Param("year") int year, Pageable pageable);

    /** Dashboard counts (FR-018 amended): rows of (status, count); missing statuses count as zero. */
    @Query("SELECT m.status, COUNT(m) FROM CatalogueMovieEntity m GROUP BY m.status")
    List<Object[]> countByStatus();

    /** Current status of an entry, used by watchlist and review rules (FR-040–FR-042). */
    @Query("SELECT m.status FROM CatalogueMovieEntity m WHERE m.id = :id")
    Optional<CatalogueMovieStatus> findStatusById(@Param("id") UUID id);
}
