-- Fase 1 (parte C): webhooks de saída e tokens pessoais do servidor MCP.

-- Endpoints de webhook. O segredo fica cifrado (AES-GCM, INTEGRATIONS_ENC_KEY): é preciso o valor puro para assinar.
CREATE TABLE webhook_endpoint (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id          BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    url               TEXT        NOT NULL,
    secret_enc        TEXT        NOT NULL,
    events            TEXT        NOT NULL,          -- lista separada por vírgula
    active            BOOLEAN     NOT NULL DEFAULT TRUE,
    failure_count     INTEGER     NOT NULL DEFAULT 0, -- tentativas seguidas que falharam
    disabled_reason   TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_webhook_endpoint_owner ON webhook_endpoint (owner_id);

-- Fila e registro de entregas. Mesma ideia da tabela job: FOR UPDATE SKIP LOCKED + espera crescente (next_try_at).
CREATE TABLE webhook_delivery (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    endpoint_id       BIGINT      NOT NULL REFERENCES webhook_endpoint (id) ON DELETE CASCADE,
    event             TEXT        NOT NULL,
    payload_json      TEXT        NOT NULL,
    status            TEXT        NOT NULL DEFAULT 'PENDING', -- PENDING, PROCESSING, SUCCESS, FAILED
    attempts          INTEGER     NOT NULL DEFAULT 0,
    next_try_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    locked_at         TIMESTAMPTZ,
    last_status_code  INTEGER,
    last_error        TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    delivered_at      TIMESTAMPTZ
);
CREATE INDEX idx_webhook_delivery_due ON webhook_delivery (next_try_at) WHERE status = 'PENDING';
CREATE INDEX idx_webhook_delivery_endpoint ON webhook_delivery (endpoint_id, id DESC);

-- Tokens pessoais do MCP. Só o hash (SHA-256) é guardado; o token aparece uma vez, na criação.
CREATE TABLE mcp_token (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id      BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name          TEXT        NOT NULL,
    token_hash    TEXT        NOT NULL UNIQUE,
    prefix        TEXT        NOT NULL,              -- primeiros caracteres, só para a pessoa reconhecer o token
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_used_at  TIMESTAMPTZ,
    revoked_at    TIMESTAMPTZ
);
CREATE INDEX idx_mcp_token_owner ON mcp_token (owner_id);
