-- Agenda e robô de reunião ("Ouvira Notetaker"), como o read.ai.
-- Tokens da agenda ficam cifrados (AES-GCM, INTEGRATIONS_ENC_KEY), como em integration.

-- Uma conexão de agenda por usuário e fornecedor (GOOGLE, OUTLOOK, DEMO).
CREATE TABLE calendar_connection (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id          BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    provider          TEXT        NOT NULL,
    account_email     TEXT,
    access_token_enc  TEXT        NOT NULL,
    refresh_token_enc TEXT,
    token_expires_at  TIMESTAMPTZ,
    scopes            TEXT,
    sync_token        TEXT,                 -- syncToken (Google) ou deltaLink (Microsoft)
    watch_id          TEXT,                 -- canal (Google) ou assinatura (Microsoft) de notificação
    watch_resource_id TEXT,
    watch_expires_at  TIMESTAMPTZ,
    last_synced_at    TIMESTAMPTZ,
    last_error        TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_calendar_connection UNIQUE (owner_id, provider)
);
CREATE INDEX idx_calendar_connection_watch ON calendar_connection (watch_id);

-- Eventos com link de reunião (Meet, Teams, Zoom). auto_join: NULL = vale a regra do usuário; true/false = escolha no evento.
CREATE TABLE calendar_event (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id          BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    connection_id     BIGINT      NOT NULL REFERENCES calendar_connection (id) ON DELETE CASCADE,
    external_id       TEXT        NOT NULL,
    title             TEXT,
    starts_at         TIMESTAMPTZ NOT NULL,
    ends_at           TIMESTAMPTZ NOT NULL,
    meeting_url       TEXT        NOT NULL,
    platform          TEXT        NOT NULL,  -- MEET, TEAMS, ZOOM
    organizer_email   TEXT,
    organizer_self    BOOLEAN     NOT NULL DEFAULT FALSE,
    external_guests   BOOLEAN     NOT NULL DEFAULT FALSE,
    attendees_json    TEXT        NOT NULL DEFAULT '[]',
    auto_join         BOOLEAN,
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_calendar_event UNIQUE (connection_id, external_id)
);
CREATE INDEX idx_calendar_event_owner_start ON calendar_event (owner_id, starts_at);

-- Sessão do robô. Também é a fila: o bot/ reivindica linhas AGENDADO com run_at vencido (FOR UPDATE SKIP LOCKED).
-- Duas pessoas na mesma reunião: uma sessão "dona" (a que roda o robô) e as outras apontam para ela (host_session_id).
CREATE TABLE bot_session (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id           BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    calendar_event_id  BIGINT      REFERENCES calendar_event (id) ON DELETE SET NULL,
    meeting_id         BIGINT      REFERENCES meeting (id) ON DELETE SET NULL,
    host_session_id    BIGINT      REFERENCES bot_session (id) ON DELETE SET NULL,
    platform           TEXT        NOT NULL,
    meeting_url        TEXT        NOT NULL,
    meeting_key        TEXT        NOT NULL,  -- plataforma + código da sala, para achar a mesma reunião
    title              TEXT,
    starts_at          TIMESTAMPTZ NOT NULL,
    ends_at            TIMESTAMPTZ,
    run_at             TIMESTAMPTZ NOT NULL,  -- quando o robô deve entrar (início - 1 min)
    status             TEXT        NOT NULL DEFAULT 'AGENDADO',
    status_timeline    TEXT        NOT NULL DEFAULT '[]',  -- JSON: [{"status","at","detail"}]
    detail             TEXT,                  -- aviso em PT-BR para a pessoa (não admitido, limite, erro)
    error_code         TEXT,
    manual             BOOLEAN     NOT NULL DEFAULT FALSE,  -- veio do botão "Enviar robô agora"
    claimed_at         TIMESTAMPTZ,
    joined_at          TIMESTAMPTZ,
    left_at            TIMESTAMPTZ,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_bot_session_due ON bot_session (run_at) WHERE status = 'AGENDADO' AND host_session_id IS NULL;
CREATE INDEX idx_bot_session_owner ON bot_session (owner_id, starts_at DESC);
CREATE INDEX idx_bot_session_key ON bot_session (meeting_key, starts_at);
CREATE UNIQUE INDEX uq_bot_session_event ON bot_session (calendar_event_id)
    WHERE calendar_event_id IS NOT NULL AND status <> 'CANCELADO';

-- Configurações do robô por usuário. rule: TODAS, ORGANIZO, EXTERNOS, NENHUMA.
CREATE TABLE bot_settings (
    owner_id    BIGINT PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    rule        TEXT        NOT NULL DEFAULT 'TODAS',
    bot_name    TEXT        NOT NULL DEFAULT 'Ouvira Notetaker',
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
