-- Até onde a última leitura completa da agenda foi. As leituras parciais ficam presas a essa janela, então a agenda é lida
-- inteira de novo uma vez por dia. Nulo (conexões de antes desta versão): a próxima sincronização é completa.
ALTER TABLE calendar_connection ADD COLUMN synced_until TIMESTAMPTZ;
