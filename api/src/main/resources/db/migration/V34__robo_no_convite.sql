-- Robô no convite pelo Ouvira (#472): o e-mail do robô está entre os convidados deste evento.
-- Vem da própria agenda a cada sincronização, então tirar o robô direto no Google também desliga aqui.
ALTER TABLE calendar_event ADD COLUMN bot_invited BOOLEAN NOT NULL DEFAULT FALSE;
