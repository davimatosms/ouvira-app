-- Indicação na lista de espera: cada inscrição tem um código próprio e pode ter sido indicada por outra.
ALTER TABLE waitlist
    ADD COLUMN ref_code    TEXT,
    ADD COLUMN referred_by BIGINT REFERENCES waitlist (id) ON DELETE SET NULL;

-- Código para quem já estava na lista (10 caracteres hexadecimais, minúsculos).
UPDATE waitlist SET ref_code = substr(md5(random()::text || id::text || clock_timestamp()::text), 1, 10)
WHERE ref_code IS NULL;

CREATE UNIQUE INDEX waitlist_ref_code_key ON waitlist (ref_code);
CREATE INDEX waitlist_referred_by_idx ON waitlist (referred_by);
