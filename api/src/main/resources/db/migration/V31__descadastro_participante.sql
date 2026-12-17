-- #317: quem pediu para não receber mais a transcrição das reuniões em que participou.
-- Guarda só o SHA-256 do e-mail normalizado (minúsculo, sem espaços), nunca o e-mail em si.
CREATE TABLE email_suppression (
    email_hash  TEXT        PRIMARY KEY,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
