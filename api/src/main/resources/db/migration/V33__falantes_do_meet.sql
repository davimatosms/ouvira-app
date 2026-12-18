-- #443: quem o Meet mostrou falando durante a gravação do robô (JSON: lista de {name, startMs, endMs}, em ms desde
-- o início do áudio). null = o robô não informou. Usado para dar nome aos falantes da transcrição.
ALTER TABLE bot_session ADD COLUMN speakers_json TEXT;
