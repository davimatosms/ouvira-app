-- Uso do modelo reserva de transcrição (whisper-large-v3-turbo), contado à parte do principal (#511).
-- Tabela separada, só aditiva: a versão anterior da API continua lendo e gravando só a groq_usage.
CREATE TABLE groq_turbo_usage (LIKE groq_usage INCLUDING ALL);
