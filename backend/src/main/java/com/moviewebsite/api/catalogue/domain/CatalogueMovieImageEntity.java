package com.moviewebsite.api.catalogue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Metadata of a stored catalogue image (V6). The bytes live in {@link CatalogueImageDataEntity} so
 * no query on this entity can load them by accident (SPEC-007 §4). A replacement gets a new ID.
 */
@Entity
@Table(name = "catalogue_movie_images")
public class CatalogueMovieImageEntity {

    @Id
    private UUID id;

    @Column(name = "movie_id", nullable = false)
    private UUID movieId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ImageKind kind;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(name = "byte_size", nullable = false)
    private int byteSize;

    @Column(name = "rights_confirmed", nullable = false)
    private boolean rightsConfirmed;

    @Column(length = 200)
    private String credit;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    protected CatalogueMovieImageEntity() {}

    public CatalogueMovieImageEntity(
            UUID id, UUID movieId, ImageKind kind, String contentType, int width, int height,
            int byteSize, String credit, UUID createdByUserId, Instant createdAt) {
        this.id = id;
        this.movieId = movieId;
        this.kind = kind;
        this.contentType = contentType;
        this.width = width;
        this.height = height;
        this.byteSize = byteSize;
        this.rightsConfirmed = true;
        this.credit = credit;
        this.createdByUserId = createdByUserId;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getMovieId() {
        return movieId;
    }

    public ImageKind getKind() {
        return kind;
    }

    public String getContentType() {
        return contentType;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getByteSize() {
        return byteSize;
    }

    public String getCredit() {
        return credit;
    }
}
