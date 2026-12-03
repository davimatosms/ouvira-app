-- Perguntar (RAG): a tabela chunk nasceu na V2 (embedding vector(384), tsv, índices HNSW e GIN).
-- Aqui só guardamos qual modelo gerou cada vetor (para reindexar se o modelo mudar)
-- e um índice para apagar/reindexar os trechos de uma reunião.
ALTER TABLE chunk ADD COLUMN embedding_model TEXT;
CREATE INDEX idx_chunk_owner_meeting ON chunk (owner_id, meeting_id, start_ms);
