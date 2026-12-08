-- SPEC-006 (FR-022–FR-028): review moderation state and the append-only admin audit log.
-- Additive only: existing reviews become VISIBLE.

ALTER TABLE reviews
    ADD COLUMN visibility        VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
    ADD COLUMN hidden_at         TIMESTAMPTZ NULL,
    ADD COLUMN hidden_by_user_id UUID        NULL,
    ADD CONSTRAINT fk_reviews_hidden_by
        FOREIGN KEY (hidden_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    ADD CONSTRAINT chk_reviews_visibility CHECK (visibility IN ('VISIBLE', 'HIDDEN')),
    ADD CONSTRAINT chk_reviews_hidden_at CHECK ((visibility = 'HIDDEN') = (hidden_at IS NOT NULL));

CREATE INDEX idx_reviews_visibility_updated ON reviews (visibility, updated_at DESC);

-- No foreign keys: entries hold IDs only and must outlive deleted users or reviews (SPEC-006 §4).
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
