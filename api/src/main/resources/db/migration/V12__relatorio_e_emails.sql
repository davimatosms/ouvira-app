-- Relatório mais rico (tópicos e perguntas em aberto) e e-mails de recapitulação e resumo da semana.

-- Reuniões antigas ficam com listas vazias.
ALTER TABLE summary
    ADD COLUMN topics_json         JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN open_questions_json JSONB NOT NULL DEFAULT '[]'::jsonb;

-- Preferências de e-mail (notify_email, da V6, segue sendo o aviso simples de "reunião pronta").
ALTER TABLE app_user
    ADD COLUMN recap_email    BOOLEAN     NOT NULL DEFAULT TRUE,
    ADD COLUMN weekly_email   BOOLEAN     NOT NULL DEFAULT TRUE,
    ADD COLUMN weekly_sent_at TIMESTAMPTZ;
