-- Coach de fala: cache do cálculo por reunião (métricas por falante, sem nomes; os nomes vêm na leitura).
CREATE TABLE coach_report (
    meeting_id   BIGINT      PRIMARY KEY REFERENCES meeting (id) ON DELETE CASCADE,
    version      INTEGER     NOT NULL,
    report_json  JSONB       NOT NULL,
    computed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Pastas de equipe (workspaces): papéis 'dono' e 'membro'.
CREATE TABLE team (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        TEXT        NOT NULL,
    owner_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE team_member (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    team_id    BIGINT      NOT NULL REFERENCES team (id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    role       TEXT        NOT NULL CHECK (role IN ('dono', 'membro')),
    joined_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (team_id, user_id)
);
CREATE INDEX idx_team_member_user ON team_member (user_id);

-- Convite por e-mail (sempre em minúsculas). status: pendente, aceito, recusado.
CREATE TABLE team_invite (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    team_id       BIGINT      NOT NULL REFERENCES team (id) ON DELETE CASCADE,
    email         TEXT        NOT NULL,
    invited_by    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    status        TEXT        NOT NULL DEFAULT 'pendente' CHECK (status IN ('pendente', 'aceito', 'recusado')),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    responded_at  TIMESTAMPTZ
);
CREATE INDEX idx_team_invite_email ON team_invite (email) WHERE status = 'pendente';
CREATE UNIQUE INDEX uq_team_invite_pendente ON team_invite (team_id, email) WHERE status = 'pendente';

-- Reunião compartilhada com uma equipe: leitura de transcrição, resumo e tarefas. O áudio nunca é compartilhado.
CREATE TABLE meeting_team (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    meeting_id  BIGINT      NOT NULL REFERENCES meeting (id) ON DELETE CASCADE,
    team_id     BIGINT      NOT NULL REFERENCES team (id) ON DELETE CASCADE,
    shared_by   BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    shared_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (meeting_id, team_id)
);
CREATE INDEX idx_meeting_team_team ON meeting_team (team_id);
