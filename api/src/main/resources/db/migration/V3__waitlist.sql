CREATE TABLE waitlist (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email          TEXT        NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    confirmed_at   TIMESTAMPTZ,
    confirm_token  TEXT        NOT NULL UNIQUE,
    source         TEXT,
    CONSTRAINT waitlist_email_lower CHECK (email = lower(email)),
    CONSTRAINT waitlist_email_unique UNIQUE (email)
);
