# Database Design, ERD, and Migration Specification

> **Status:** `V1`–`V4` implemented (`SPEC-001`, `SPEC-003`, `SPEC-004`, `SPEC-005`); `V5` proposed in `SPEC-006` (Admin Portal, awaiting SPEC approval)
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
        varchar(20) visibility "V5: VISIBLE | HIDDEN (default VISIBLE)"
        timestamptz hidden_at "V5: set only when HIDDEN"
        uuid hidden_by_user_id FK "V5: nullable, ON DELETE SET NULL"
    }

    ADMIN_AUDIT_LOG {
        uuid id PK
        uuid actor_id "nullable (system actor); no FK, IDs only"
        varchar(40) action "ADMIN_BOOTSTRAPPED | USER_SUSPENDED | USER_REACTIVATED | REVIEW_HIDDEN | REVIEW_RESTORED"
        varchar(20) target_type "USER | REVIEW"
        uuid target_id "no FK; survives target deletion"
        varchar(500) reason "nullable only for ADMIN_BOOTSTRAPPED"
        varchar(20) before_state
        varchar(20) after_state
        timestamptz created_at
    }
```

`ADMIN_AUDIT_LOG` deliberately has no foreign keys (SPEC-006 §4): entries are append-only, kept indefinitely, and must outlive deleted users or reviews.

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
| next free (expected `V6`) | TMDB watchlist snapshot retention (proposal only, `docs/compliance/TMDB-RETENTION-REMEDIATION-PLAN.md`) | not yet specified |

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

### `V5__admin_moderation_and_audit.sql` (SPEC-006, proposed)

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
