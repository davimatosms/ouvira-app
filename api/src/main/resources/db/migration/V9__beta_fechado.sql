-- Etapa 10 (beta fechado): convites da lista de espera e feedback dos usuários.

-- Convite de uso único. Só o hash (SHA-256) do código é guardado; reenviar gera código novo.
CREATE TABLE invite (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    waitlist_id    BIGINT      REFERENCES waitlist (id) ON DELETE SET NULL,
    email          TEXT        NOT NULL,
    code_hash      TEXT        NOT NULL UNIQUE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at     TIMESTAMPTZ NOT NULL,
    sent_at        TIMESTAMPTZ,
    used_at        TIMESTAMPTZ,
    used_by_email  TEXT,
    revoked_at     TIMESTAMPTZ,
    CONSTRAINT invite_email_lower CHECK (email = lower(email))
);
-- Cada pessoa da lista recebe no máximo um convite (reenviar reaproveita a linha).
CREATE UNIQUE INDEX invite_waitlist_unique ON invite (waitlist_id) WHERE waitlist_id IS NOT NULL;
CREATE INDEX idx_invite_email ON invite (email, created_at DESC);

CREATE TABLE feedback (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    meeting_id  BIGINT      REFERENCES meeting (id) ON DELETE SET NULL,
    text        TEXT        NOT NULL,
    rating      INTEGER,
    context     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT feedback_text_len CHECK (char_length(text) BETWEEN 1 AND 2000),
    CONSTRAINT feedback_rating_range CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT feedback_context_len CHECK (char_length(context) <= 100)
);
CREATE INDEX idx_feedback_created ON feedback (created_at DESC);
