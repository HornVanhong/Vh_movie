# Database Design, ERD, and Migration Specification

> **Status:** `V1`–`V5` implemented (`SPEC-001`, `SPEC-003`–`SPEC-006`); `V6` specified in `SPEC-007` (Admin Movie Catalogue, approved 2026-12-08; implementing in CHORE-022)
> **Engine:** PostgreSQL 16
> **Migration Tool:** Flyway (`backend/src/main/resources/db/migration/`)
> **Hibernate Mode:** `spring.jpa.hibernate.ddl-auto=validate`

---

## 1. Entity Relationship Diagram (ERD)

```mermaid
erDiagram
    USERS ||--o{ REFRESH_TOKENS : "owns"
    USERS ||--o{ WATCHLIST_ITEMS : "saves"
    USERS ||--o{ REVIEWS : "writes"
    USERS |o--o{ REVIEWS : "hides (V5, nullable)"
    CATALOGUE_MOVIES ||--o{ CATALOGUE_MOVIE_GENRES : "tagged (V6)"
    CATALOGUE_MOVIES ||--o{ CATALOGUE_MOVIE_IMAGES : "has poster/backdrop (V6)"
    CATALOGUE_MOVIE_IMAGES ||--|| CATALOGUE_IMAGE_DATA : "bytes (V6)"
    CATALOGUE_MOVIES |o--o{ WATCHLIST_ITEMS : "saved as (V6, nullable)"
    CATALOGUE_MOVIES |o--o{ REVIEWS : "reviewed as (V6, nullable)"

    USERS {
        uuid id PK
        varchar(255) email UK "normalized lowercase"
        varchar(50) display_name
        text password_hash "BCrypt"
        varchar(20) role "USER | ADMIN (default USER)"
        varchar(20) status "ACTIVE | SUSPENDED (default ACTIVE)"
        timestamptz created_at
        timestamptz updated_at
    }

    REFRESH_TOKENS {
        uuid id PK
        uuid user_id FK
        varchar(64) token_hash UK "SHA-256 hex of opaque token"
        uuid family_id "rotation family for reuse detection"
        timestamptz expires_at
        timestamptz revoked_at "nullable"
        timestamptz created_at
    }

    WATCHLIST_ITEMS {
        uuid id PK
        uuid user_id FK
        bigint tmdb_movie_id "V6: nullable; exactly one of tmdb_movie_id / catalogue_movie_id"
        uuid catalogue_movie_id FK "V6: nullable, ON DELETE RESTRICT"
        varchar(300) movie_title "minimal TMDB display snapshot; V6: NULL for catalogue rows"
        varchar(255) poster_path "nullable TMDB path"
        smallint release_year "nullable"
        timestamptz created_at
    }

    REVIEWS {
        uuid id PK
        uuid user_id FK
        bigint tmdb_movie_id "V6: nullable; exactly one of tmdb_movie_id / catalogue_movie_id"
        uuid catalogue_movie_id FK "V6: nullable, ON DELETE RESTRICT"
        smallint rating "CHECK (1..5)"
        text content "nullable, max 2000 chars"
        timestamptz created_at
        timestamptz updated_at
        varchar(20) visibility "V5: VISIBLE | HIDDEN (default VISIBLE)"
        timestamptz hidden_at "V5: set only when HIDDEN"
        uuid hidden_by_user_id FK "V5: nullable, ON DELETE SET NULL"
    }

    ADMIN_AUDIT_LOG {
        uuid id PK
        uuid actor_id "nullable (system actor); no FK, IDs only"
        varchar(40) action "V5 actions + V6 MOVIE_CREATED | MOVIE_UPDATED | MOVIE_PUBLISHED | MOVIE_ARCHIVED | MOVIE_RESTORED | MOVIE_DELETED"
        varchar(20) target_type "USER | REVIEW | MOVIE (V6)"
        uuid target_id "no FK; survives target deletion"
        varchar(500) reason "nullable only for ADMIN_BOOTSTRAPPED, MOVIE_CREATED, MOVIE_UPDATED (V6)"
        varchar(20) before_state
        varchar(20) after_state
        varchar(200) changed_fields "V6: field names, set exactly for MOVIE_UPDATED"
        timestamptz created_at
    }

    CATALOGUE_MOVIES {
        uuid id PK
        varchar(300) title
        varchar(2000) overview "nullable"
        date release_date "nullable"
        smallint runtime_minutes "nullable, 1..999"
        varchar(11) trailer_youtube_key "nullable, validated key only"
        varchar(20) status "DRAFT | PUBLISHED | ARCHIVED"
        timestamptz first_published_at "NULL exactly while DRAFT"
        timestamptz published_at "last publish/restore; ordering"
        bigint version "optimistic edit check"
        timestamptz created_at
        timestamptz updated_at
        uuid created_by_user_id FK "ON DELETE SET NULL"
        uuid updated_by_user_id FK "ON DELETE SET NULL"
    }

    CATALOGUE_MOVIE_GENRES {
        uuid movie_id PK,FK
        varchar(30) genre PK "fixed 19-code list"
    }

    CATALOGUE_MOVIE_IMAGES {
        uuid id PK "new ID on every replacement"
        uuid movie_id FK "ON DELETE CASCADE"
        varchar(10) kind "POSTER | BACKDROP, unique per movie"
        varchar(20) content_type "image/jpeg (re-encoded)"
        integer width "1..4096"
        integer height "1..4096"
        integer byte_size
        boolean rights_confirmed "must be true"
        varchar(200) credit "nullable"
        timestamptz created_at
        uuid created_by_user_id FK "ON DELETE SET NULL"
    }

    CATALOGUE_IMAGE_DATA {
        uuid image_id PK,FK "ON DELETE CASCADE"
        bytea bytes "sanitized JPEG; read only by the image endpoint"
    }
```

`ADMIN_AUDIT_LOG` deliberately has no foreign keys (SPEC-006 §4): entries are append-only, kept indefinitely, and must outlive deleted users, reviews, or catalogue entries.

---

## 2. Constraints & Indexes

| Table | Constraint / Index | Columns | Purpose |
|-------|-------------------|---------|---------|
| `users` | `pk_users` | `id` | Primary key (UUID) |
| `users` | `uq_users_email` | `email` | Case-insensitive uniqueness (stored lowercase) |
| `users` | `chk_users_role` | `role IN ('USER', 'ADMIN')` | Future-ready RBAC (`ADMIN` unused in MVP) |
| `users` | `chk_users_status` | `status IN ('ACTIVE', 'SUSPENDED')` | Account state guard |
| `refresh_tokens` | `pk_refresh_tokens` | `id` | Primary key |
| `refresh_tokens` | `fk_refresh_tokens_user` | `user_id -> users(id) ON DELETE CASCADE` | Cascade cleanup |
| `refresh_tokens` | `uq_refresh_tokens_hash` | `token_hash` | Fast lookup by hashed token |
| `refresh_tokens` | `idx_refresh_tokens_user_family` | `(user_id, family_id)` | Revoke entire family on token reuse |
| `refresh_tokens` | `idx_refresh_tokens_expires_at` | `expires_at` | Scheduled/periodic cleanup of expired rows |
| `watchlist_items` | `pk_watchlist_items` | `id` | Primary key |
| `watchlist_items` | `fk_watchlist_items_user` | `user_id -> users(id) ON DELETE CASCADE` | Cascade cleanup |
| `watchlist_items` | `uq_watchlist_user_movie` | `(user_id, tmdb_movie_id)` | Prevent duplicate movie saves per user |
| `watchlist_items` | `idx_watchlist_user_created` | `(user_id, created_at DESC)` | Fast paginated listing newest-first |
| `reviews` | `pk_reviews` | `id` | Primary key |
| `reviews` | `fk_reviews_user` | `user_id -> users(id) ON DELETE CASCADE` | Cascade cleanup |
| `reviews` | `uq_reviews_user_movie` | `(user_id, tmdb_movie_id)` | Enforce 1 review per user per movie |
| `reviews` | `chk_reviews_rating` | `rating BETWEEN 1 AND 5` | 1–5 star invariant at DB layer |
| `reviews` | `chk_reviews_content_len` | `content IS NULL OR char_length(content) <= 2000` | Length invariant at DB layer |
| `reviews` | `idx_reviews_movie_updated` | `(tmdb_movie_id, updated_at DESC)` | Fast public review pagination & rating aggregation |
| `reviews` | `chk_reviews_visibility` (V5) | `visibility IN ('VISIBLE', 'HIDDEN')` | Moderation state guard |
| `reviews` | `chk_reviews_hidden_at` (V5) | `(visibility = 'HIDDEN') = (hidden_at IS NOT NULL)` | Hidden time present exactly when hidden |
| `reviews` | `fk_reviews_hidden_by` (V5) | `hidden_by_user_id -> users(id) ON DELETE SET NULL` | Deleting an admin never deletes reviews |
| `reviews` | `idx_reviews_visibility_updated` (V5) | `(visibility, updated_at DESC)` | Admin moderation list |
| `admin_audit_log` | `pk_admin_audit_log` | `id` | Primary key |
| `admin_audit_log` | `chk_audit_action`, `chk_audit_target_type` | enum allowlists | Only known actions and targets |
| `admin_audit_log` | `chk_audit_actor`, `chk_audit_reason` | `actor_id` / `reason` required except `ADMIN_BOOTSTRAPPED` | Accountability (FR-027) |
| `admin_audit_log` | `idx_audit_created`, `idx_audit_action_created`, `idx_audit_target`, `idx_audit_actor` | see SQL | Newest-first and filtered audit views (FR-028) |
| `admin_audit_log` | `chk_audit_action`, `chk_audit_target_type`, `chk_audit_reason` (replaced in V6) | widened allowlists; reason optional for `MOVIE_CREATED`, `MOVIE_UPDATED` | Catalogue audit (FR-027 amended) |
| `admin_audit_log` | `chk_audit_changed_fields` (V6) | `(action = 'MOVIE_UPDATED') = (changed_fields IS NOT NULL)` | Field names recorded exactly for edits |
| `catalogue_movies` | `chk_catalogue_title`, `chk_catalogue_runtime`, `chk_catalogue_trailer`, `chk_catalogue_status` (V6) | see SQL | Field invariants (FR-030, FR-034) |
| `catalogue_movies` | `chk_catalogue_published_at`, `chk_catalogue_first_published` (V6) | see SQL | Status invariants; `DRAFT` ⇔ never published (FR-035, FR-036) |
| `catalogue_movies` | `idx_catalogue_status_updated`, `idx_catalogue_published` (partial) (V6) | `(status, updated_at DESC)`, `(published_at DESC) WHERE PUBLISHED` | Admin list; public newest-published lists |
| `catalogue_movie_genres` | PK `(movie_id, genre)`, `chk_catalogue_genre` (V6) | fixed list | No duplicates; only known genres |
| `catalogue_movie_images` | `uq_catalogue_image_kind`, `chk_catalogue_image_*` (V6) | `(movie_id, kind)`; type, dims ≤ 4096, rights | One image per kind; NFR-007 invariants |
| `catalogue_image_data` | PK/FK `image_id ON DELETE CASCADE` (V6) | `image_id` | Bytes separated from metadata |
| `watchlist_items` | `chk_watchlist_one_movie`, `chk_watchlist_snapshot` (V6) | see SQL | Exactly one movie reference; catalogue rows carry no TMDB snapshot |
| `watchlist_items` | `uq_watchlist_user_catalogue` (V6, partial unique) | `(user_id, catalogue_movie_id) WHERE catalogue_movie_id IS NOT NULL` | One save per user per catalogue entry |
| `reviews` | `chk_reviews_one_movie` (V6) | see SQL | Exactly one movie reference |
| `reviews` | `uq_reviews_user_catalogue` (V6, partial unique), `idx_reviews_catalogue_updated` (V6, partial) | `(user_id, catalogue_movie_id)`; `(catalogue_movie_id, updated_at DESC)` | One review per user per entry; public catalogue review pages |

---

## 3. Flyway Migration Plan

All schema changes live in `backend/src/main/resources/db/migration/` using sequential versioned SQL scripts (`V<N>__<description>.sql`):

| Version | File | Scope |
|---------|------|-------|
| `V1__create_users_table.sql` | `users` table, constraints, unique email index | `SPEC-003` |
| `V2__create_refresh_tokens_table.sql` | `refresh_tokens` table, FK, `token_hash` unique index, family & expiry indexes | `SPEC-003` |
| `V3__create_watchlist_items_table.sql` | `watchlist_items` table, FK, unique `(user_id, tmdb_movie_id)`, listing index | `SPEC-004` |
| `V4__create_reviews_table.sql` | `reviews` table, FK, unique `(user_id, tmdb_movie_id)`, rating/length checks, movie lookup index | `SPEC-005` |
| `V5__admin_moderation_and_audit.sql` | `reviews` visibility columns and checks; `admin_audit_log` table and indexes (additive) | `SPEC-006` |
| `V6__admin_movie_catalogue.sql` | Catalogue tables, images, genres; watchlist/review movie reference; audit constraint changes | `SPEC-007` (proposed) |
| next free (expected `V7`) | TMDB watchlist snapshot retention (proposal only, `docs/compliance/TMDB-RETENTION-REMEDIATION-PLAN.md`; moved from `V6` by PD-027) | not yet specified |

### Exact SQL Definitions (Reference for Phase 3–4)

```sql
-- V1__create_users_table.sql
CREATE TABLE users (
    id            UUID PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    display_name  VARCHAR(50)  NOT NULL,
    password_hash TEXT         NOT NULL,
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER',
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);

-- V2__create_refresh_tokens_table.sql
CREATE TABLE refresh_tokens (
    id          UUID PRIMARY KEY,
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL,
    family_id   UUID        NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash)
);
CREATE INDEX idx_refresh_tokens_user_family ON refresh_tokens (user_id, family_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);

-- V3__create_watchlist_items_table.sql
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

-- V4__create_reviews_table.sql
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
```

### `V5__admin_moderation_and_audit.sql` (SPEC-006, implemented)

```sql
ALTER TABLE reviews
    ADD COLUMN visibility        VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
    ADD COLUMN hidden_at         TIMESTAMPTZ NULL,
    ADD COLUMN hidden_by_user_id UUID        NULL REFERENCES users (id) ON DELETE SET NULL,
    ADD CONSTRAINT chk_reviews_visibility CHECK (visibility IN ('VISIBLE', 'HIDDEN')),
    ADD CONSTRAINT chk_reviews_hidden_at CHECK ((visibility = 'HIDDEN') = (hidden_at IS NOT NULL));

CREATE INDEX idx_reviews_visibility_updated ON reviews (visibility, updated_at DESC);

CREATE TABLE admin_audit_log (
    id           UUID         PRIMARY KEY,
    actor_id     UUID         NULL,
    action       VARCHAR(40)  NOT NULL,
    target_type  VARCHAR(20)  NOT NULL,
    target_id    UUID         NOT NULL,
    reason       VARCHAR(500) NULL,
    before_state VARCHAR(20)  NULL,
    after_state  VARCHAR(20)  NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_audit_action CHECK (action IN
        ('ADMIN_BOOTSTRAPPED', 'USER_SUSPENDED', 'USER_REACTIVATED', 'REVIEW_HIDDEN', 'REVIEW_RESTORED')),
    CONSTRAINT chk_audit_target_type CHECK (target_type IN ('USER', 'REVIEW')),
    CONSTRAINT chk_audit_actor CHECK (actor_id IS NOT NULL OR action = 'ADMIN_BOOTSTRAPPED'),
    CONSTRAINT chk_audit_reason CHECK (reason IS NOT NULL OR action = 'ADMIN_BOOTSTRAPPED')
);

CREATE INDEX idx_audit_created        ON admin_audit_log (created_at DESC);
CREATE INDEX idx_audit_action_created ON admin_audit_log (action, created_at DESC);
CREATE INDEX idx_audit_target         ON admin_audit_log (target_type, target_id, created_at DESC);
CREATE INDEX idx_audit_actor          ON admin_audit_log (actor_id, created_at DESC);
```

### `V6__admin_movie_catalogue.sql` (SPEC-007, proposed)

Design notes: SPEC-007 §4.

```sql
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
```
