-- #317: nomes que o robô viu na reunião (JSON com uma lista de textos; null = o robô não informou)
-- e registro de cada transcrição enviada a um participante (evita mandar duas vezes e conta o limite do dia).
ALTER TABLE bot_session ADD COLUMN participants_json TEXT;

CREATE TABLE participant_email_log (
    meeting_id  BIGINT      NOT NULL REFERENCES meeting (id) ON DELETE CASCADE,
    email_hash  TEXT        NOT NULL,
    sent_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (meeting_id, email_hash)
);
CREATE INDEX participant_email_log_sent_at ON participant_email_log (sent_at);
