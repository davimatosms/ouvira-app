-- Notas ao vivo, parte 2 (issue #136): transcrição durante a reunião.
-- Só colunas novas e opcionais.
-- até onde o áudio já chegou (início do último trecho recebido, em ms)
ALTER TABLE meeting ADD COLUMN live_audio_ms       INTEGER;
-- até onde a transcrição ao vivo já foi e quando foi o último pedido (no máximo 2 por minuto)
ALTER TABLE meeting ADD COLUMN live_transcribed_ms INTEGER;
ALTER TABLE meeting ADD COLUMN live_transcribed_at TIMESTAMPTZ;
