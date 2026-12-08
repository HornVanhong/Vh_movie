package com.moviewebsite.api.catalogue.repository;

import com.moviewebsite.api.catalogue.domain.CatalogueMovieImageEntity;
import com.moviewebsite.api.catalogue.domain.CatalogueMovieStatus;
import com.moviewebsite.api.catalogue.domain.ImageKind;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Image metadata (no bytes). Deleting a row cascades to its bytes in the database (V6). */
public interface CatalogueMovieImageRepository extends JpaRepository<CatalogueMovieImageEntity, UUID> {

    /** What the image endpoint needs to decide visibility (FR-043) before loading any bytes. */
    interface ServingView {
        String getContentType();

        CatalogueMovieStatus getStatus();
    }

    Optional<CatalogueMovieImageEntity> findByMovieIdAndKind(UUID movieId, ImageKind kind);

    List<CatalogueMovieImageEntity> findByMovieIdIn(Collection<UUID> movieIds);

    @Query("""
            SELECT i.contentType AS contentType, m.status AS status
              FROM CatalogueMovieImageEntity i, CatalogueMovieEntity m
             WHERE m.id = i.movieId AND i.id = :id
            """)
    Optional<ServingView> findServingView(@Param("id") UUID id);

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("DELETE FROM CatalogueMovieImageEntity i WHERE i.id = :id")
    int deleteImage(@Param("id") UUID id);
}
