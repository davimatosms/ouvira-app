-- Histórico do Perguntar: a pergunta, a resposta e as citações de cada pessoa, para ela voltar depois.
CREATE TABLE ask_history (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id        BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    question       TEXT        NOT NULL,
    answer         TEXT        NOT NULL,
    citations_json JSONB       NOT NULL DEFAULT '[]'::jsonb,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ask_history_user ON ask_history (user_id, created_at DESC);
