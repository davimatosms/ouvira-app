-- Compartilhar (v0.2): no máximo um link por reunião e data de criação.
-- A tabela share_link nasceu na V2 (com ON DELETE CASCADE em meeting, que já cobre
-- reunião apagada e conta excluída). Aqui só completamos o que o contrato pede.
ALTER TABLE share_link ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();

-- Se houver mais de um link por reunião (não deveria), fica o mais novo.
DELETE FROM share_link a USING share_link b WHERE a.meeting_id = b.meeting_id AND a.id < b.id;

CREATE UNIQUE INDEX uq_share_link_meeting ON share_link (meeting_id);
