-- Áudio guardado na conta (com prazo de retenção) e aceite opcional de uso para treino de IA.

-- Áudio que fica na reunião depois do processamento. NULL = sem áudio (nunca teve, expirou ou foi apagado).
ALTER TABLE meeting
    ADD COLUMN audio_path           TEXT,
    ADD COLUMN audio_size_bytes     BIGINT,
    ADD COLUMN audio_content_type   TEXT,
    ADD COLUMN audio_expires_at     TIMESTAMPTZ,
    -- Preenchido quando a pessoa revoga o aceite: a reunião não pode entrar em conjunto de treino.
    ADD COLUMN training_excluded_at TIMESTAMPTZ;
CREATE INDEX idx_meeting_audio_expires ON meeting (audio_expires_at) WHERE audio_path IS NOT NULL;

-- Aceite atual de uso para treino (desligado por padrão: tudo NULL). Versão = texto que a pessoa viu.
ALTER TABLE app_user
    ADD COLUMN training_consent_at      TIMESTAMPTZ,
    ADD COLUMN training_consent_version TEXT;

-- Histórico de aceites e revogações (prova). Some junto com a conta.
CREATE TABLE training_consent_event (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    action      TEXT        NOT NULL,
    version     TEXT        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT training_consent_event_action CHECK (action IN ('ACCEPTED', 'REVOKED'))
);
CREATE INDEX idx_training_consent_user ON training_consent_event (user_id, created_at DESC);
