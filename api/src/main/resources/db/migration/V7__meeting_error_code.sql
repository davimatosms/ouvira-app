-- Etapa 8: motivo estável da falha (enum MeetingErrorCode), exposto como errorCode na API.
ALTER TABLE meeting ADD COLUMN error_code TEXT;
