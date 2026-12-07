-- Sentimento (por falante, por tópico e da reunião) vem do mesmo JSON do resumo; engajamento é calculado
-- sem LLM e fica dentro de coach_report.report_json (por falante). Reuniões antigas ficam com NULL.
ALTER TABLE summary ADD COLUMN sentiment_json JSONB;

-- Consulta semanal do Coaching Trends: reuniões da dona por data e status.
CREATE INDEX idx_meeting_owner_status_created ON meeting (owner_id, status, created_at DESC);
