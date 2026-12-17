-- Transcrição para os participantes (#317): um link público por reunião, só com a transcrição.
-- Diferente do share_link do dono: não expira e não tem resumo. Some junto com a reunião.
CREATE TABLE transcript_link (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    meeting_id  BIGINT      NOT NULL UNIQUE REFERENCES meeting (id) ON DELETE CASCADE,
    token       TEXT        NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
