-- Apagar a reunião não devolve os minutos do dia (#523): a duração do job apagado continua contando no dia do envio.
-- Só aditiva: a versão anterior da API ignora a tabela.
CREATE TABLE deleted_usage (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id       BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    job_created_at TIMESTAMPTZ NOT NULL,
    audio_seconds  INTEGER     NOT NULL
);
CREATE INDEX idx_deleted_usage_owner ON deleted_usage (owner_id, job_created_at);
