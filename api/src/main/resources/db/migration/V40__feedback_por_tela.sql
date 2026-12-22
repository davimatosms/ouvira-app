-- Feedback por tela: só a nota já vale como resposta, então o texto passa a ser opcional.
-- O limite de 1 a 2000 caracteres (feedback_text_len) continua valendo quando há texto.
ALTER TABLE feedback ALTER COLUMN text DROP NOT NULL;
ALTER TABLE feedback ADD CONSTRAINT feedback_nota_ou_texto CHECK (text IS NOT NULL OR rating IS NOT NULL);

-- Quando o app abriu sozinho a pergunta de feedback (uma vez por pessoa, em qualquer aparelho).
ALTER TABLE app_user ADD COLUMN feedback_prompted_at TIMESTAMPTZ;

-- Última vez que a extensão avisou que começou a gravar, mesmo sem notas ao vivo (plano Grátis).
-- Serve só para a pergunta não abrir no meio de uma gravação.
ALTER TABLE app_user ADD COLUMN extension_recording_at TIMESTAMPTZ;
