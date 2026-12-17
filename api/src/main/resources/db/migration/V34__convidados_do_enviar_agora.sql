-- #317: quem pode receber a transcrição de uma reunião sem evento da agenda ("Enviar robô agora").
-- JSON no mesmo formato dos convidados do evento ([{email, name, self}]); null = ninguém informado.
-- Vem dos e-mails que a pessoa digitou e, numa nova tentativa depois que o robô da agenda falhou, dos convidados do evento.
ALTER TABLE bot_session ADD COLUMN invited_json TEXT;
