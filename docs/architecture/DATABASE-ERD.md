# Database Design, ERD, and Migration Specification

> **Status:** Proposed for Phase 2 Approval (linked to `SPEC-001`, `SPEC-003`, `SPEC-004`, `SPEC-005`)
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
        bigint tmdb_movie_id
        varchar(300) movie_title "minimal display snapshot"
        varchar(255) poster_path "nullable TMDB path"
        smallint release_year "nullable"
        timestamptz created_at
    }

    REVIEWS {
        uuid id PK
        uuid user_id FK
        bigint tmdb_movie_id
        smallint rating "CHECK (1..5)"
        text content "nullable, max 2000 chars"
        timestamptz created_at
        timestamptz updated_at
    }
```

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

---

## 3. Flyway Migration Plan

All schema changes live in `backend/src/main/resources/db/migration/` using sequential versioned SQL scripts (`V<N>__<description>.sql`):

| Version | File | Scope |
|---------|------|-------|
| `V1__create_users_table.sql` | `users` table, constraints, unique email index | `SPEC-003` |
| `V2__create_refresh_tokens_table.sql` | `refresh_tokens` table, FK, `token_hash` unique index, family & expiry indexes | `SPEC-003` |
| `V3__create_watchlist_items_table.sql` | `watchlist_items` table, FK, unique `(user_id, tmdb_movie_id)`, listing index | `SPEC-004` |
| `V4__create_reviews_table.sql` | `reviews` table, FK, unique `(user_id, tmdb_movie_id)`, rating/length checks, movie lookup index | `SPEC-005` |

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
