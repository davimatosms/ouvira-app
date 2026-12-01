-- Etapa 7: livro de uso da cota da Groq, reset mensal preguiçoso e preferência de e-mail.

-- Uso da conta da Groq (compartilhada por todos os usuários), por janela de hora e de dia (UTC).
-- kind: STT (Whisper) ou LLM. As colunas remaining_* guardam o último valor dos headers x-ratelimit-*.
-- Substitui a groq_usage provisória da V2 (nunca usada pelo código). Achado no CI com Postgres real:
-- sem este DROP a V6 falhava num banco do zero ("relation groq_usage already exists").
DROP TABLE groq_usage;
CREATE TABLE groq_usage (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind                TEXT        NOT NULL CHECK (kind IN ('STT', 'LLM')),
    period              TEXT        NOT NULL CHECK (period IN ('HOUR', 'DAY')),
    window_start        TIMESTAMPTZ NOT NULL,
    audio_seconds       INTEGER     NOT NULL DEFAULT 0,
    requests            INTEGER     NOT NULL DEFAULT 0,
    tokens              BIGINT      NOT NULL DEFAULT 0,
    remaining_requests  BIGINT,
    remaining_tokens    BIGINT,
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (kind, period, window_start)
);

-- Duração do áudio na fila (usada na estimativa de custo e na previsão).
ALTER TABLE job ADD COLUMN audio_seconds INTEGER;

-- usage_month: primeiro dia do mês a que monthly_seconds_used se refere. Zera quando o mês muda.
-- notify_email: avisar por e-mail quando a reunião ficar pronta.
ALTER TABLE app_user
    ADD COLUMN usage_month  DATE    NOT NULL DEFAULT date_trunc('month', now())::date,
    ADD COLUMN notify_email BOOLEAN NOT NULL DEFAULT true;
