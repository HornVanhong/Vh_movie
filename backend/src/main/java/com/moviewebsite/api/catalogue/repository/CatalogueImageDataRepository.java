package com.moviewebsite.api.catalogue.repository;

import com.moviewebsite.api.catalogue.domain.CatalogueImageDataEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** The only access path to stored image bytes (SPEC-007 §4). */
public interface CatalogueImageDataRepository extends JpaRepository<CatalogueImageDataEntity, UUID> {

    @Query("SELECT d.bytes FROM CatalogueImageDataEntity d WHERE d.imageId = :imageId")
    Optional<byte[]> findBytes(@Param("imageId") UUID imageId);
}
