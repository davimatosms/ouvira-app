-- Origem das inscrições na lista de espera: além de source (utm_source, site que indicou ou "direto"),
-- guarda utm_medium, utm_campaign e só o host do site de onde a pessoa veio (sem caminho, sem query).
ALTER TABLE waitlist
    ADD COLUMN utm_medium   TEXT,
    ADD COLUMN utm_campaign TEXT,
    ADD COLUMN referrer     TEXT;
