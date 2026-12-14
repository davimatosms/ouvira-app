-- Deduplicação dos alertas do admin que sobrevive a reinício da API (antes ficava só em memória).
CREATE TABLE admin_alert (
    alert_key    TEXT        PRIMARY KEY,
    last_sent_at TIMESTAMPTZ NOT NULL
);
