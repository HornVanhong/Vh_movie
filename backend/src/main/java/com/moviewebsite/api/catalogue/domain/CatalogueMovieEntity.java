package com.moviewebsite.api.catalogue.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** VH Movie catalogue entry (Flyway V6, SPEC-007). Its ID space never overlaps TMDB IDs (PD-029). */
@Entity
@Table(name = "catalogue_movies")
public class CatalogueMovieEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(length = 2000)
    private String overview;

    @Column(name = "release_date")
    private LocalDate releaseDate;

    @Column(name = "runtime_minutes")
    private Short runtimeMinutes;

    @Column(name = "trailer_youtube_key", length = 11)
    private String trailerYoutubeKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CatalogueMovieStatus status;

    @Column(name = "first_published_at")
    private Instant firstPublishedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    /** Optimistic edit check (PD-041); bumped by every change, including artwork (SPEC-007 A-3). */
    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "updated_by_user_id")
    private UUID updatedByUserId;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "catalogue_movie_genres", joinColumns = @JoinColumn(name = "movie_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "genre", nullable = false, length = 30)
    private Set<CatalogueGenre> genres = new HashSet<>();

    /**
     * The ID is assigned by the application, so Spring Data cannot tell a new entry from a stored
     * one by its ID; without this flag {@code save} would merge, and a merged new entry with genres
     * starts at version 1 instead of 0.
     */
    @Transient
    private boolean newEntry = true;

    protected CatalogueMovieEntity() {}

    @Override
    public boolean isNew() {
        return newEntry;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        this.newEntry = false;
    }

    public CatalogueMovieEntity(UUID id, UUID actorId, Instant now) {
        this.id = id;
        this.status = CatalogueMovieStatus.DRAFT;
        this.createdAt = now;
        this.updatedAt = now;
        this.createdByUserId = actorId;
        this.updatedByUserId = actorId;
    }

    /** Marks the row changed by {@code actorId}; dirty columns make JPA bump {@link #version}. */
    public void touch(UUID actorId, Instant now) {
        this.updatedAt = now;
        this.updatedByUserId = actorId;
    }

    /** Applies a status change already validated by the service (SPEC-007 §2.5). */
    public void changeStatus(CatalogueMovieStatus target, Instant now) {
        if (target == CatalogueMovieStatus.PUBLISHED) {
            if (firstPublishedAt == null) {
                firstPublishedAt = now;
            }
            publishedAt = now;
        }
        this.status = target;
    }

    /** Genres in the fixed list order (PD-036). */
    public List<CatalogueGenre> getGenresInOrder() {
        return genres.isEmpty() ? List.of() : List.copyOf(EnumSet.copyOf(genres));
    }

    public void replaceGenres(Collection<CatalogueGenre> newGenres) {
        genres.clear();
        genres.addAll(newGenres);
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getOverview() {
        return overview;
    }

    public void setOverview(String overview) {
        this.overview = overview;
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(LocalDate releaseDate) {
        this.releaseDate = releaseDate;
    }

    public Integer getRuntimeMinutes() {
        return runtimeMinutes == null ? null : runtimeMinutes.intValue();
    }

    public void setRuntimeMinutes(Integer runtimeMinutes) {
        this.runtimeMinutes = runtimeMinutes == null ? null : runtimeMinutes.shortValue();
    }

    public String getTrailerYoutubeKey() {
        return trailerYoutubeKey;
    }

    public void setTrailerYoutubeKey(String trailerYoutubeKey) {
        this.trailerYoutubeKey = trailerYoutubeKey;
    }

    public CatalogueMovieStatus getStatus() {
        return status;
    }

    public Instant getFirstPublishedAt() {
        return firstPublishedAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
