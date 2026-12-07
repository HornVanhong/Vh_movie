CREATE TABLE watchlist_items (
    id             UUID         PRIMARY KEY,
    user_id        UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    tmdb_movie_id  BIGINT       NOT NULL,
    movie_title    VARCHAR(300) NOT NULL,
    poster_path    VARCHAR(255) NULL,
    release_year   SMALLINT     NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_watchlist_user_movie UNIQUE (user_id, tmdb_movie_id),
    CONSTRAINT chk_watchlist_tmdb_id CHECK (tmdb_movie_id > 0)
);

CREATE INDEX idx_watchlist_user_created ON watchlist_items (user_id, created_at DESC);
