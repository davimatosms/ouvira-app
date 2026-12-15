-- Notas ao vivo, parte 1 (issue #135): a reunião nasce com status 'LIVE' e recebe o áudio em trechos.
-- Só colunas novas e opcionais; reuniões existentes não mudam.
ALTER TABLE meeting ADD COLUMN live_started_at TIMESTAMPTZ;
ALTER TABLE meeting ADD COLUMN live_notes_md   TEXT;
-- arquivo que cresce com os trechos (chave no AudioStorage) e o último trecho gravado; -1 = nenhum ainda
ALTER TABLE meeting ADD COLUMN live_audio_key  TEXT;
ALTER TABLE meeting ADD COLUMN live_last_seq   INTEGER;
