-- Etapa 4: campos extras de reunião, tarefa e fila de jobs.
ALTER TABLE meeting
    ADD COLUMN type      TEXT    NOT NULL DEFAULT 'geral',
    ADD COLUMN step      TEXT,
    ADD COLUMN progress  INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN error     TEXT;
CREATE INDEX idx_meeting_owner_status ON meeting (owner_id, status);

ALTER TABLE task ADD COLUMN start_ms INTEGER;

-- run_after: espera crescente entre tentativas.
ALTER TABLE job
    ADD COLUMN run_after  TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();

CREATE INDEX idx_job_processing ON job (locked_at) WHERE status = 'PROCESSING';
CREATE INDEX idx_job_meeting ON job (meeting_id, id DESC);
