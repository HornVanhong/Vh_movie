package com.moviewebsite.api.review.domain;

import com.moviewebsite.api.user.domain.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Persistence entity mapping {@code reviews} (Flyway V4; moderation columns added in V5). */
@Entity
@Table(name = "reviews")
public class ReviewEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "tmdb_movie_id", nullable = false)
    private long tmdbMovieId;

    @Column(nullable = false)
    private short rating;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReviewVisibility visibility = ReviewVisibility.VISIBLE;

    @Column(name = "hidden_at")
    private Instant hiddenAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hidden_by_user_id")
    private UserEntity hiddenBy;

    protected ReviewEntity() {}

    public ReviewEntity(
            UUID id,
            UserEntity user,
            long tmdbMovieId,
            short rating,
            String content,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.user = user;
        this.tmdbMovieId = tmdbMovieId;
        this.rating = rating;
        this.content = content;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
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

    public short getRating() {
        return rating;
    }

    public void setRating(short rating) {
        this.rating = rating;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public ReviewVisibility getVisibility() {
        return visibility;
    }

    public Instant getHiddenAt() {
        return hiddenAt;
    }

    public UserEntity getHiddenBy() {
        return hiddenBy;
    }

    public boolean isHidden() {
        return visibility == ReviewVisibility.HIDDEN;
    }

    /** Hides the review; rating, content and {@code updatedAt} are left unchanged (SPEC-006 §2.7). */
    public void hide(UserEntity moderator, Instant at) {
        this.visibility = ReviewVisibility.HIDDEN;
        this.hiddenAt = at;
        this.hiddenBy = moderator;
    }

    /** Makes the review public again and clears the moderation fields (SPEC-006 §2.7). */
    public void restore() {
        this.visibility = ReviewVisibility.VISIBLE;
        this.hiddenAt = null;
        this.hiddenBy = null;
    }
}
