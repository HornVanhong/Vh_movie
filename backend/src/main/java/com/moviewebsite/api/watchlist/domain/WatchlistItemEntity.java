package com.moviewebsite.api.watchlist.domain;

import com.moviewebsite.api.user.domain.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Persistence entity mapping {@code watchlist_items} managed by Flyway V3. */
@Entity
@Table(name = "watchlist_items")
public class WatchlistItemEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    /** Exactly one of {@code tmdbMovieId} / {@code catalogueMovieId} is set (V6, SPEC-007 §2.1). */
    @Column(name = "tmdb_movie_id")
    private Long tmdbMovieId;

    /** Catalogue rows carry no snapshot: title, poster and year come from the live entry (FR-040). */
    @Column(name = "catalogue_movie_id")
    private UUID catalogueMovieId;

    @Column(name = "movie_title", length = 300)
    private String movieTitle;

    @Column(name = "poster_path", length = 255)
    private String posterPath;

    @Column(name = "release_year")
    private Short releaseYear;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WatchlistItemEntity() {}

    public static WatchlistItemEntity forCatalogueMovie(UUID id, UserEntity user, UUID catalogueMovieId, Instant now) {
        WatchlistItemEntity item = new WatchlistItemEntity();
        item.id = id;
        item.user = user;
        item.catalogueMovieId = catalogueMovieId;
        item.createdAt = now;
        return item;
    }

    public WatchlistItemEntity(
            UUID id,
            UserEntity user,
            long tmdbMovieId,
            String movieTitle,
            String posterPath,
            Short releaseYear,
            Instant createdAt) {
        this.id = id;
        this.user = user;
        this.tmdbMovieId = tmdbMovieId;
        this.movieTitle = movieTitle;
        this.posterPath = posterPath;
        this.releaseYear = releaseYear;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UserEntity getUser() {
        return user;
    }

    public Long getTmdbMovieId() {
        return tmdbMovieId;
    }

    public UUID getCatalogueMovieId() {
        return catalogueMovieId;
    }

    public String getMovieTitle() {
        return movieTitle;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public Short getReleaseYear() {
        return releaseYear;
    }

    public Integer getReleaseYearAsInteger() {
        return releaseYear != null ? releaseYear.intValue() : null;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
