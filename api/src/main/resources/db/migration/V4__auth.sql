ALTER TABLE app_user
    ADD COLUMN google_sub    TEXT UNIQUE,
    ADD COLUMN avatar_url    TEXT,
    ADD COLUMN last_login_at TIMESTAMPTZ;

-- Códigos de login por e-mail. Só o hash (HMAC-SHA256 com pepper) é guardado, nunca o código.
CREATE TABLE login_code (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email       TEXT        NOT NULL,
    code_hash   TEXT        NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    attempts    INTEGER     NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_login_code_email ON login_code (email, created_at DESC);
