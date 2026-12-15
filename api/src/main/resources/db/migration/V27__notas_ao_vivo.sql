-- Notas ao vivo, parte 3 (issue #139): notas com IA e limpeza de reunião ao vivo abandonada.
-- Só colunas novas e opcionais.
-- quando as notas foram atualizadas e até onde da transcrição elas já cobrem (ms)
ALTER TABLE meeting ADD COLUMN live_notes_at      TIMESTAMPTZ;
ALTER TABLE meeting ADD COLUMN live_notes_ms      INTEGER;
-- último trecho de áudio recebido, para achar reunião abandonada
ALTER TABLE meeting ADD COLUMN live_last_chunk_at TIMESTAMPTZ;
