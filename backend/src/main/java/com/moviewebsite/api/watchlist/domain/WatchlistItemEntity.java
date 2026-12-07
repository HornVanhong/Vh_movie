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

    @Column(name = "tmdb_movie_id", nullable = false)
    private long tmdbMovieId;

    @Column(name = "movie_title", nullable = false, length = 300)
    private String movieTitle;

    @Column(name = "poster_path", length = 255)
    private String posterPath;

    @Column(name = "release_year")
    private Short releaseYear;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WatchlistItemEntity() {}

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

    public long getTmdbMovieId() {
        return tmdbMovieId;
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
