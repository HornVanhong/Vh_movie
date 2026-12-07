CREATE TABLE reviews (
    id             UUID        PRIMARY KEY,
    user_id        UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    tmdb_movie_id  BIGINT      NOT NULL,
    rating         SMALLINT    NOT NULL,
    content        TEXT        NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_reviews_user_movie UNIQUE (user_id, tmdb_movie_id),
    CONSTRAINT chk_reviews_tmdb_id CHECK (tmdb_movie_id > 0),
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT chk_reviews_content_len CHECK (content IS NULL OR char_length(content) <= 2000)
);

CREATE INDEX idx_reviews_movie_updated ON reviews (tmdb_movie_id, updated_at DESC);
