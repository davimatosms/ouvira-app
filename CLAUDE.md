# Ouvira

Plataforma web de transcrição e resumo de reuniões em PT-BR, com separação por falante (diarização), resumo, decisões, tarefas e perguntas sobre o histórico (RAG).

**Documento completo do projeto:** `docs/ouvira.md`. Leia antes de qualquer decisão de arquitetura, stack ou visual.

## Regras do projeto
- **Tudo precisa caber em free tier.** Não sugerir nem adicionar serviço pago. Ver a seção 2 de `docs/ouvira.md`.
- **Backend em Java 21 + Spring Boot 3.** Sem Python no MVP: transcrição via API da Groq, diarização e embeddings via ONNX (sherpa-onnx) dentro da JVM.
- **Backend segue o padrão MVC**, em camadas: `controller` (só HTTP) → `service` (regras de negócio) → `repository` (Spring Data JPA), com `model` (entidades), `dto` (requests/responses em records; controllers nunca expõem entidades), `config`, `exception` (`@RestControllerAdvice`, erros em PT-BR) e `provider` (interfaces e implementações dos fornecedores). A View é o front Next.js; a API responde JSON.
- **Banco:** PostgreSQL + pgvector. A fila de jobs também é o Postgres (`FOR UPDATE SKIP LOCKED`), sem RabbitMQ.
- **Hospedagem:** VPS da Hostinger (KVM 2: 2 vCPUs, 8 GB, x86_64), dividida com outros sites; `docker-compose` com a API em `127.0.0.1:8080` atrás do Nginx da VPS (certbot). Rodar um job de cada vez. Passo a passo em `docs/deploy.md`.
- **O áudio fica guardado na conta de quem gravou: 7 dias no plano Grátis e 1 ano nos planos pagos (ouvir de novo é recurso pago). Pode ser apagado a qualquer momento. Uso para treino de IA só com aceite opcional (desligado por padrão).** Os dados ficam no perfil de quem gravou.
- **Não usar o Gemini no plano gratuito** (os dados podem ser usados pelo Google). Groq é o fornecedor de IA.
- Fornecedores ficam atrás das interfaces `SpeechToText`, `Diarizer` e `LlmClient`.
- **Planos (decididos em 07/12/2026):** Grátis, Pro R$ 39 (anual R$ 29), Equipe R$ 59 (anual R$ 45, mín. 3), Empresa R$ 89 (anual R$ 69, mín. 10), por usuário/mês. Cobrança pela Stripe (só taxa por venda). Roadmap de paridade com o read.ai em `docs/plano-paridade-readai.md`.
- Respeitar a cota gratuita da Groq (limite por conta, compartilhado entre todos os usuários) na fila.

## Visual
- Paleta D em todo o produto (landing, app, ícones, extensão): navy `#0E1A2B` (texto), azul vivo `#2459E8` (ação), céu `#CFE0F2`, névoa `#F4F7FB` (fundo), ardósia `#4A5A70`, branco. Títulos de tela em Bricolage Grotesque 800 (`font-display`), resto em Inter. Tokens só em `web/app/globals.css`; tabela, contraste e cores dos falantes na seção 7 de `docs/ouvira.md`.
- Falantes nunca em azul (não confundir com ação). Landing: `web/components/landing/`, design em `docs/design/landing-v2/`.
- Marca: símbolo abstrato "Fala e escuta" (sem mascote), fala em navy e escuta em azul. Arquivos em `docs/icone/marca/*-d.svg`; ícones gerados por `docs/icone/gerador/icones_d.py`.

## Design (FigCraft)
- Um arquivo só pro projeto: `docs/design/Ouvira.figcraft`, com **uma página por design** ("00 · Marca", "01 · Landing page", ...).
- Cada design é gerado como SVG por um script em `docs/design/<pagina>/gerador.py` (Python sem dependências) e importado no FigCraft, que vira camadas editáveis.
- Nos SVGs, ids de gradiente, filtro e clipPath começam com `g`, `f` ou `c` e nunca repetem o id de uma camada: o FigCraft descarta a camada quando há colisão.
- Plano da landing: `docs/landing-page.md`.

## Estrutura
```
api/          # Spring Boot (Java 21)
web/          # Next.js (Cloudflare Pages)
extension/    # Extensão Chrome (v0.2)
infra/        # docker-compose, Caddy, backups, GitHub Actions
docs/         # ouvira.md e referências
```

## Por onde começar
Seguir o MVP (v0.1) do roadmap na seção 8 de `docs/ouvira.md`.
