-- #174: "sair de todos os dispositivos". Cada usuário tem uma versão de sessão; o JWT carrega a versão
-- de quando foi emitido e deixa de valer quando ela sobe. Só ADICIONA a coluna (tokens antigos, sem a
-- versão, contam como 0 e seguem valendo até a primeira troca).
ALTER TABLE app_user ADD COLUMN token_version INT NOT NULL DEFAULT 0;
