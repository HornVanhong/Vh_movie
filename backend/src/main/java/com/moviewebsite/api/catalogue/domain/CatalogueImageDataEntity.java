package com.moviewebsite.api.catalogue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Sanitized JPEG bytes of one catalogue image (V6); written once, read only by the image endpoint. */
@Entity
@Table(name = "catalogue_image_data")
public class CatalogueImageDataEntity {

    @Id
    @Column(name = "image_id")
    private UUID imageId;

    @Column(nullable = false)
    private byte[] bytes;

    protected CatalogueImageDataEntity() {}

    public CatalogueImageDataEntity(UUID imageId, byte[] bytes) {
        this.imageId = imageId;
        this.bytes = bytes;
    }
}
