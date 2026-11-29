CREATE TABLE app_user (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email                 TEXT        NOT NULL UNIQUE,
    name                  TEXT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    monthly_seconds_used  INTEGER     NOT NULL DEFAULT 0
);

CREATE TABLE meeting (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    title       TEXT,
    source      TEXT        NOT NULL DEFAULT 'upload',
    started_at  TIMESTAMPTZ,
    duration_s  INTEGER,
    status      TEXT        NOT NULL DEFAULT 'QUEUED',
    language    TEXT        NOT NULL DEFAULT 'pt',
    template    TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_meeting_owner ON meeting (owner_id, created_at DESC);

CREATE TABLE speaker (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    meeting_id    BIGINT NOT NULL REFERENCES meeting (id) ON DELETE CASCADE,
    label         TEXT   NOT NULL,
    display_name  TEXT,
    UNIQUE (meeting_id, label)
);

CREATE TABLE segment (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    meeting_id  BIGINT  NOT NULL REFERENCES meeting (id) ON DELETE CASCADE,
    speaker_id  BIGINT  REFERENCES speaker (id) ON DELETE SET NULL,
    start_ms    INTEGER NOT NULL,
    end_ms      INTEGER NOT NULL,
    text        TEXT    NOT NULL
);
CREATE INDEX idx_segment_meeting ON segment (meeting_id, start_ms);

CREATE TABLE summary (
    meeting_id      BIGINT PRIMARY KEY REFERENCES meeting (id) ON DELETE CASCADE,
    summary_md      TEXT        NOT NULL,
    decisions_json  JSONB       NOT NULL DEFAULT '[]'::jsonb,
    model           TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE task (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    meeting_id     BIGINT  NOT NULL REFERENCES meeting (id) ON DELETE CASCADE,
    assignee_text  TEXT,
    description    TEXT    NOT NULL,
    due_date       DATE,
    done           BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_task_meeting ON task (meeting_id);

CREATE TABLE chunk (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    meeting_id   BIGINT  NOT NULL REFERENCES meeting (id) ON DELETE CASCADE,
    owner_id     BIGINT  NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    start_ms     INTEGER NOT NULL,
    end_ms       INTEGER NOT NULL,
    speaker_ids  BIGINT[] NOT NULL DEFAULT '{}',
    text         TEXT    NOT NULL,
    tsv          tsvector GENERATED ALWAYS AS (to_tsvector('portuguese', text)) STORED,
    embedding    vector(384)
);
CREATE INDEX idx_chunk_meeting ON chunk (meeting_id);
CREATE INDEX idx_chunk_owner ON chunk (owner_id);
CREATE INDEX idx_chunk_tsv ON chunk USING GIN (tsv);
CREATE INDEX idx_chunk_embedding ON chunk USING hnsw (embedding vector_cosine_ops);

CREATE TABLE share_link (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    meeting_id          BIGINT      NOT NULL REFERENCES meeting (id) ON DELETE CASCADE,
    token               TEXT        NOT NULL UNIQUE,
    expires_at          TIMESTAMPTZ,
    include_transcript  BOOLEAN     NOT NULL DEFAULT FALSE
);

CREATE TABLE job (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    meeting_id  BIGINT      NOT NULL REFERENCES meeting (id) ON DELETE CASCADE,
    step        TEXT        NOT NULL DEFAULT 'PREPARE',
    status      TEXT        NOT NULL DEFAULT 'QUEUED',
    attempts    INTEGER     NOT NULL DEFAULT 0,
    audio_path  TEXT,
    error       TEXT,
    locked_at   TIMESTAMPTZ,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Fila: SELECT ... WHERE status = 'QUEUED' ORDER BY id FOR UPDATE SKIP LOCKED
CREATE INDEX idx_job_queue ON job (id) WHERE status = 'QUEUED';

CREATE TABLE groq_usage (
    window_start   TIMESTAMPTZ PRIMARY KEY,
    audio_seconds  INTEGER NOT NULL DEFAULT 0,
    requests       INTEGER NOT NULL DEFAULT 0
);
