-- #422: reunião que se repete (a daily, por exemplo) vira uma série na Agenda, e a escolha do robô vale para a série.
-- series_key: id da série no fornecedor (Google recurringEventId, Outlook seriesMasterId); null = reunião avulsa.
-- series_auto_join: cópia da escolha da série neste evento (null = sem escolha), para não consultar a tabela a cada data.
ALTER TABLE calendar_event ADD COLUMN series_key TEXT;
ALTER TABLE calendar_event ADD COLUMN series_auto_join BOOLEAN;
CREATE INDEX calendar_event_series ON calendar_event (connection_id, series_key) WHERE series_key IS NOT NULL;

-- Escolha feita para a série inteira. Vale também para as datas que ainda vão chegar na sincronização.
CREATE TABLE calendar_series_choice (
    connection_id BIGINT      NOT NULL REFERENCES calendar_connection (id) ON DELETE CASCADE,
    series_key    TEXT        NOT NULL,
    auto_join     BOOLEAN     NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (connection_id, series_key)
);
