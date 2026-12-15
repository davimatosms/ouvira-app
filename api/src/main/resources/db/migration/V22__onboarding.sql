-- Quando a pessoa terminou (ou pulou até o fim) as boas-vindas. Nulo = ainda mostrar as boas-vindas.
-- Antes, o app decidia pelo nome vazio, e quem entra com o Google já chega com nome (issue 94).
ALTER TABLE app_user ADD COLUMN onboarded_at TIMESTAMPTZ;
