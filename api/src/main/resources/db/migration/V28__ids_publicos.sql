-- #161: id público aleatório (UUID) nas tabelas cujos ids aparecem nas rotas e respostas da API.
-- Só ADICIONA colunas: a chave interna (BIGINT) e as ligações entre tabelas não mudam, e as linhas
-- que já existem recebem um UUID novo pelo DEFAULT. Lista de espera, convites do beta e indicações
-- (waitlist, invite) não são tocados: os links já enviados usam token/código, não id.
-- gen_random_uuid() é nativo no PostgreSQL 13+ (produção roda o 16).

ALTER TABLE meeting          ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE task             ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE team             ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE team_invite      ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE app_user         ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE webhook_endpoint ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE webhook_delivery ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE mcp_token        ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE ask_history      ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE bot_session      ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE calendar_event   ADD COLUMN public_id UUID NOT NULL DEFAULT gen_random_uuid();

CREATE UNIQUE INDEX ux_meeting_public_id          ON meeting (public_id);
CREATE UNIQUE INDEX ux_task_public_id             ON task (public_id);
CREATE UNIQUE INDEX ux_team_public_id             ON team (public_id);
CREATE UNIQUE INDEX ux_team_invite_public_id      ON team_invite (public_id);
CREATE UNIQUE INDEX ux_app_user_public_id         ON app_user (public_id);
CREATE UNIQUE INDEX ux_webhook_endpoint_public_id ON webhook_endpoint (public_id);
CREATE UNIQUE INDEX ux_webhook_delivery_public_id ON webhook_delivery (public_id);
CREATE UNIQUE INDEX ux_mcp_token_public_id        ON mcp_token (public_id);
CREATE UNIQUE INDEX ux_ask_history_public_id      ON ask_history (public_id);
CREATE UNIQUE INDEX ux_bot_session_public_id      ON bot_session (public_id);
CREATE UNIQUE INDEX ux_calendar_event_public_id   ON calendar_event (public_id);
