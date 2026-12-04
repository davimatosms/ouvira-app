-- Integrações (Notion, Trello, Slack): uma conexão por usuário e serviço.
-- O token de acesso fica cifrado (AES-GCM, chave INTEGRATIONS_ENC_KEY); nunca em texto puro.
CREATE TABLE integration (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id          BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    type              TEXT        NOT NULL,
    access_token_enc  TEXT        NOT NULL,
    account_name      TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_integration_owner_type UNIQUE (owner_id, type)
);
