-- Quem o Meet mostrou falando, enviado pela extensão (#470), no mesmo formato de bot_session.speakers_json:
-- uma lista JSON de {name, startMs, endMs}. Nulo quando a extensão não mandou nada.
ALTER TABLE meeting ADD COLUMN speakers_json TEXT;
