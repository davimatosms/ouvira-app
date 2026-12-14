---
name: verificar-ouvira
description: Verificação do Ouvira antes de abrir ou aprovar um PR. Use sempre que terminar uma mudança (DEV) ou revisar um PR (QA). Roda os mesmos comandos do CI e diz o que precisa de prova extra.
---

# Verificar o Ouvira

Rode só as partes que a mudança toca, e diga no PR o que rodou e o resultado.
Nada de "deve funcionar": cole a saída curta (último bloco do Maven/npm) no PR.

## API (`api/`), Java 21 + Spring Boot
- Testes unitários: `cd api && ./mvnw -B test`
- Unitários + integração (precisa de Postgres com pgvector): `cd api && OUVIRA_IT=true ./mvnw -B verify`
  - Sem Docker/Postgres na sessão, rode só `test` e escreva no PR que a integração fica para o CI.
- Mudou uma rota? Confira `docs/api-contrato.md` e `api/README.md` e atualize no mesmo PR.
- Nova migration Flyway: só aditiva (nova tabela, nova coluna com default). Nada de `DROP`, `ALTER ... TYPE` ou `DELETE` em dado existente.
- Siga o MVC do `CLAUDE.md`: controller só HTTP, regra no service, DTOs em records, erros em PT-BR.

## Bot (`bot/`)
- `cd bot && ./mvnw -B verify`
- A entrada real no Meet/Teams não roda aqui: não diga que testou.

## Web (`web/`), Next.js export estático
- `cd web && npm ci && npm run lint && npm run build && test -f out/index.html`
- Mudança visual: siga a paleta D e as fontes do `CLAUDE.md`. Tokens só em `web/app/globals.css`.

## Extensão (`extension/`)
- `cd extension && npm ci && npm run build`

## Bug
- Primeiro um teste que falha reproduzindo o bug, depois a correção, depois o teste passando.

## O que nunca dá para provar aqui
Chave real da Groq, SMTP real, Stripe real, robô entrando em reunião real, modelos ONNX na VPS.
Se o critério de aceite depende disso, o PR leva a etiqueta `precisa-do-davi` e para.
