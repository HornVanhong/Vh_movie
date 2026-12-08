-- SPEC-007 (Admin Movie Catalogue, Increment E): catalogue entries, artwork, genres;
-- watchlist/review movie reference (TMDB or catalogue); audit constraint changes. PD-027.

CREATE TABLE catalogue_movies (
    id                  UUID          PRIMARY KEY,
    title               VARCHAR(300)  NOT NULL,
    overview            VARCHAR(2000) NULL,
    release_date        DATE          NULL,
    runtime_minutes     SMALLINT      NULL,
    trailer_youtube_key VARCHAR(11)   NULL,
    status              VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    first_published_at  TIMESTAMPTZ   NULL,
    published_at        TIMESTAMPTZ   NULL,
    version             BIGINT        NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by_user_id  UUID          NULL REFERENCES users (id) ON DELETE SET NULL,
    updated_by_user_id  UUID          NULL REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_catalogue_title CHECK (char_length(btrim(title)) BETWEEN 1 AND 300),
    CONSTRAINT chk_catalogue_runtime CHECK (runtime_minutes IS NULL OR runtime_minutes BETWEEN 1 AND 999),
    CONSTRAINT chk_catalogue_trailer CHECK (trailer_youtube_key IS NULL OR trailer_youtube_key ~ '^[A-Za-z0-9_-]{11}$'),
    CONSTRAINT chk_catalogue_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    CONSTRAINT chk_catalogue_published_at CHECK (status <> 'PUBLISHED' OR published_at IS NOT NULL),
    CONSTRAINT chk_catalogue_first_published CHECK ((status = 'DRAFT') = (first_published_at IS NULL))
);
CREATE INDEX idx_catalogue_status_updated   ON catalogue_movies (status, updated_at DESC);
CREATE INDEX idx_catalogue_published        ON catalogue_movies (published_at DESC) WHERE status = 'PUBLISHED';

CREATE TABLE catalogue_movie_genres (
    movie_id UUID        NOT NULL REFERENCES catalogue_movies (id) ON DELETE CASCADE,
    genre    VARCHAR(30) NOT NULL,
    PRIMARY KEY (movie_id, genre),
    CONSTRAINT chk_catalogue_genre CHECK (genre IN ('ACTION','ADVENTURE','ANIMATION','COMEDY','CRIME',
        'DOCUMENTARY','DRAMA','FAMILY','FANTASY','HISTORY','HORROR','MUSIC','MYSTERY','ROMANCE',
        'SCIENCE_FICTION','TV_MOVIE','THRILLER','WAR','WESTERN'))
);

CREATE TABLE catalogue_movie_images (
    id                 UUID         PRIMARY KEY,
    movie_id           UUID         NOT NULL REFERENCES catalogue_movies (id) ON DELETE CASCADE,
    kind               VARCHAR(10)  NOT NULL,
    content_type       VARCHAR(20)  NOT NULL,
    width              INTEGER      NOT NULL,
    height             INTEGER      NOT NULL,
    byte_size          INTEGER      NOT NULL,
    rights_confirmed   BOOLEAN      NOT NULL,
    credit             VARCHAR(200) NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by_user_id UUID         NULL REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT uq_catalogue_image_kind UNIQUE (movie_id, kind),
    CONSTRAINT chk_catalogue_image_kind CHECK (kind IN ('POSTER', 'BACKDROP')),
    CONSTRAINT chk_catalogue_image_type CHECK (content_type = 'image/jpeg'),
    CONSTRAINT chk_catalogue_image_dims CHECK (width BETWEEN 1 AND 4096 AND height BETWEEN 1 AND 4096),
    CONSTRAINT chk_catalogue_image_size CHECK (byte_size > 0),
    CONSTRAINT chk_catalogue_image_rights CHECK (rights_confirmed)
);

CREATE TABLE catalogue_image_data (
    image_id UUID  PRIMARY KEY REFERENCES catalogue_movie_images (id) ON DELETE CASCADE,
    bytes    BYTEA NOT NULL
);

-- Watchlist: exactly one movie reference; catalogue rows carry no TMDB snapshot
ALTER TABLE watchlist_items
    ALTER COLUMN tmdb_movie_id DROP NOT NULL,
    ALTER COLUMN movie_title   DROP NOT NULL,
    ADD COLUMN catalogue_movie_id UUID NULL REFERENCES catalogue_movies (id) ON DELETE RESTRICT,
    ADD CONSTRAINT chk_watchlist_one_movie CHECK ((tmdb_movie_id IS NULL) <> (catalogue_movie_id IS NULL)),
    ADD CONSTRAINT chk_watchlist_snapshot CHECK (
        (tmdb_movie_id IS NOT NULL AND movie_title IS NOT NULL)
        OR (catalogue_movie_id IS NOT NULL AND movie_title IS NULL AND poster_path IS NULL AND release_year IS NULL));
CREATE UNIQUE INDEX uq_watchlist_user_catalogue ON watchlist_items (user_id, catalogue_movie_id)
    WHERE catalogue_movie_id IS NOT NULL;

-- Reviews: exactly one movie reference
ALTER TABLE reviews
    ALTER COLUMN tmdb_movie_id DROP NOT NULL,
    ADD COLUMN catalogue_movie_id UUID NULL REFERENCES catalogue_movies (id) ON DELETE RESTRICT,
    ADD CONSTRAINT chk_reviews_one_movie CHECK ((tmdb_movie_id IS NULL) <> (catalogue_movie_id IS NULL));
CREATE UNIQUE INDEX uq_reviews_user_catalogue ON reviews (user_id, catalogue_movie_id)
    WHERE catalogue_movie_id IS NOT NULL;
CREATE INDEX idx_reviews_catalogue_updated ON reviews (catalogue_movie_id, updated_at DESC)
    WHERE catalogue_movie_id IS NOT NULL;

-- Audit: widen allowlists, relax reason for catalogue create/edit, add changed_fields
ALTER TABLE admin_audit_log DROP CONSTRAINT chk_audit_action;
ALTER TABLE admin_audit_log DROP CONSTRAINT chk_audit_target_type;
ALTER TABLE admin_audit_log DROP CONSTRAINT chk_audit_reason;
ALTER TABLE admin_audit_log
    ADD COLUMN changed_fields VARCHAR(200) NULL,
    ADD CONSTRAINT chk_audit_action CHECK (action IN
        ('ADMIN_BOOTSTRAPPED', 'USER_SUSPENDED', 'USER_REACTIVATED', 'REVIEW_HIDDEN', 'REVIEW_RESTORED',
         'MOVIE_CREATED', 'MOVIE_UPDATED', 'MOVIE_PUBLISHED', 'MOVIE_ARCHIVED', 'MOVIE_RESTORED', 'MOVIE_DELETED')),
    ADD CONSTRAINT chk_audit_target_type CHECK (target_type IN ('USER', 'REVIEW', 'MOVIE')),
    ADD CONSTRAINT chk_audit_reason CHECK (reason IS NOT NULL
        OR action IN ('ADMIN_BOOTSTRAPPED', 'MOVIE_CREATED', 'MOVIE_UPDATED')),
    ADD CONSTRAINT chk_audit_changed_fields CHECK ((action = 'MOVIE_UPDATED') = (changed_fields IS NOT NULL));
