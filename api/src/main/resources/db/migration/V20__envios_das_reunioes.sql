-- Histórico dos envios de cada reunião para Notion, Trello e Slack (só os que deram certo).
-- Serve para avisar "já enviado" antes de mandar de novo e criar duplicatas.
CREATE TABLE meeting_export (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    meeting_id    BIGINT      NOT NULL REFERENCES meeting (id) ON DELETE CASCADE,
    owner_id      BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    tipo          TEXT        NOT NULL,
    conteudo      TEXT        NOT NULL,
    target_id     TEXT        NOT NULL,
    created_count INTEGER     NOT NULL,
    url           TEXT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_meeting_export_meeting ON meeting_export (meeting_id);
