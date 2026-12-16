# Estado do desenvolvimento

Atualizado em 15/12/2026. Fotografia do que existe **no código** (`api/`, `web/`, `extension/`, `infra/`), não do que está no ar: a API está sendo publicada na VPS da Hostinger (12/12/2026, `docs/deploy.md`). Visão geral e arquitetura: `docs/ouvira.md`. Integrações: `docs/arquitetura-integracoes.md`. Rotas: `docs/api-contrato.md` e `api/README.md`.

Legenda: **pronto** = implementado e coberto por teste automatizado; **parcial** = implementado, mas falta uma peça ou uma validação real; **pendente** = não existe.

## Fluxo principal (extensão primeiro)

1. A extensão (`extension/src/background.ts`, `offscreen.ts`) captura o áudio da aba com `tabCapture` + `MediaRecorder` (webm/opus) em um documento offscreen; mistura o microfone se a pessoa permitir.
2. Nos planos pagos, ao começar, a extensão abre a reunião com `POST /api/meetings/live` e manda o áudio em trechos de ~5 s (`extension/src/live.ts`, #177). No Grátis, no demo ou se o ao vivo não começa, "Parar" envia o arquivo inteiro por `POST /api/meetings` (multipart, `extension/src/api.ts`). Sem nenhum envio manual.
3. A API grava o áudio e cria `meeting` + `job` na mesma transação. O `JobWorker` (um job por vez, `FOR UPDATE SKIP LOCKED`) roda o `MeetingPipeline`: PREPARE (ffmpeg) → TRANSCRIBE (Groq Whisper) → DIARIZE (sherpa-onnx) → ALIGN → SUMMARIZE (Groq LLM) → SAVE → FINALIZE; depois `ChunkIndexer` indexa para o Perguntar. Numa reunião ao vivo (#137, #138, #142), a transcrição chega durante a gravação (no máximo 2 pedidos por minuto; sem cota, fica para o fim) e as notas de IA a cada ~5 min de fala. No "Parar", o pipeline só transcreve o que sobrou, diariza o áudio inteiro e segue o resumo normal.
4. A lista do app (`web/components/app/MeetingsView.tsx`) consulta a API a cada 5 s quando há reunião em andamento (20 s quando não há) e mostra "Transcrevendo…" ou "Ao vivo". Com `X-Next-Cursor`, aparece "Carregar mais" (#200); filtros e busca ficam no endereço (#206). A tela da reunião acompanha o SSE `GET /api/meetings/{id}/events` (no ao vivo, também `live.segment` e `live.notes`, #146). O id da reunião na API é um UUID (#171). Rota da reunião: `/app/reuniao/?id=`.
5. Importar arquivo (`UploadModal.tsx`) é o caminho secundário; `RecordModal.tsx` explica o passo a passo da extensão.

## Funcionalidades

| Funcionalidade | Estado | Onde no código | Tela no FigCraft |
|---|---|---|---|
| Login Google e código por e-mail, JWT | parcial (falta client id do Google, Turnstile e SMTP reais) | `AuthController`, `AuthService`, `LoginCodeService`, `NimbusGoogleTokenVerifier`, `TurnstileCaptchaVerifier`, `SmtpEmailSender`; limite por IP no código e no Google (#132); web `LoginView.tsx` | "01 · Entrar" (app-web-pro) e página 08 |
| Sair de todos os dispositivos | pronto | `POST /api/me/logout-all` (`UserService`, `TokenVersions`, versão no JWT, V29, #182); web `AccountView.tsx` (#187) | `docs/design/conta-sessoes/` |
| Beta fechado (lista de espera com e-mail em HTML; a vaga vale ao se inscrever e a confirmação é opcional, #148; quem indica sobe na fila, #130; convites, feedback, admin) | pronto | `WaitlistController`, `InviteService`, `BetaAccessService`, `FeedbackController`, `AdminController`; V3, V9, V23, V24 | "10 · Beta fechado", página 16 (quadros 01 e 02) e `docs/design/indicacao/` |
| Boas-vindas (4 passos, inclusive conectar agendas e integrações, sem bloquear) | pronto | `POST /api/me/onboarding`, `onboarded_at` (V22); web `/app/boas-vindas/`, `OnboardingConnections.tsx` (#95) | página 22 (`docs/design/onboarding/`) |
| Upload e fila no Postgres | pronto | `MeetingController`, `UploadService`, `JobWorker`, `JobQueueRepository`; 5 envios por minuto e 30 por hora, com `Retry-After` (#176); a web diz quanto esperar (#190); V5 | páginas 08 e `app-web-v2` |
| Transcrição (Groq Whisper) | parcial (nunca rodou com chave real) | `GroqSpeechToText` (prompt de estilo em português, #99), `FfmpegAudioConverter` | — |
| Diarização (sherpa-onnx) | parcial (nunca rodou com os modelos no ARM) | `SherpaDiarizer`, `Aligner`; `Dockerfile` baixa jars e modelos | — |
| Resumo, decisões, tarefas, templates por tipo | pronto (LLM só testado com mocks) | `SummaryService`, `GroqLlmClient`, `prompts/tipo-*.txt` | "05 · Reunião pronta" |
| Renomear falantes, editar resumo | pronto | `PATCH /api/meetings/{id}` (`UpdateMeetingRequest`) | páginas 08, `app-web-v2` |
| Cota da Groq na fila e limites por usuário | pronto | `GroqQuotaService` (reuniões ao vivo reservam parte da hora, #138), `QueueService`, `UsageService`; V6 | página 08 (quadros "fila com posição", "teto diário") |
| Áudio guardado por plano (7 dias no Grátis, 1 ano nos pagos), tocar (Range) só nos pagos, apagar sempre, purga diária, prazo recalculado ao mudar de plano | pronto | `AudioService`, `LocalAudioStorage`, `MeetingController` (`/audio`, `402 PLAN_REQUIRED` no Grátis); V11, V15; web `MeetingView.tsx` (player travado) | página 13, quadros "05 · reunião, áudio guardado" e "15 · reunião, áudio travado" |
| Planos (Grátis, Pro, Equipe, Empresa), assinatura e licenças | pronto no código e nos testes; nunca rodou com o Stripe de verdade | `PlanService`, `PlanCatalog`, `Plan`, `Entitlement`, `Subscription`, `seat_assignment`; V15; web `PlansView.tsx` (`/app/planos`), `Pricing.tsx` (landing), `lib/plans.ts` | "17 · Planos" (`docs/design/planos/`) |
| Cobrança pelo Stripe (checkout, portal, webhook) | parcial (no beta sem `STRIPE_SECRET_KEY` o checkout fica fechado: 409 e `/app/planos` avisa que abre depois do beta, #152; webhook testado com assinatura HMAC real; nenhuma chamada ao Stripe real) | `BillingService`, `BillingController` (`GET /api/billing/status`), `BillingProvider`, `StripeBillingProvider`, `FakeBillingProvider` (aberto só com `BILLING_DEMO_CHECKOUT=true`); `billing_event` | — |
| Aceite opcional de treino de IA (desligado por padrão) | pronto o registro; pendente o uso | `TrainingConsentService`, `TrainingConsentController`; V11 | página 13, quadro "08 · conta" |
| Tópicos com tempo, perguntas em aberto, tempo de fala | pronto | `SummaryService`, `SpeakerStats`; V12 | página 13, quadros 01 a 03 |
| E-mail de recapitulação, resumo da semana, preferências, descadastro | parcial (nunca enviado por SMTP real) | `MeetingNotifier`, `WeeklyDigestService`, `EmailComposer`, `UnsubscribeController`; `templates/email/`; V12 | página 13, quadros 12 e 13 |
| Perguntar (RAG híbrido com citações) | parcial (a imagem já traz o modelo ONNX, #153; o compose repassa `OUVIRA_EMBEDDING_ENABLED`, padrão false, #159; falta ligar `true` em produção) | `AskController`, `AskService`, `ChunkIndexer`, `OnnxEmbedder`, `ChunkRepository`, histórico em `GET`/`DELETE /api/ask/history` (V21) e lista de perguntas recentes na web; V10 | página 08 (Perguntar) e quadro 16 de `app-web-novos` (perguntas recentes) |
| Tela de tarefas (minhas e por equipe, equipe só leitura, exportar CSV) | pronto | `TaskController`, `TaskService`, `ScopeController`; web `TasksView.tsx` (seletor de escopo) e `lib/csv.ts` (#201) | `app-web-pro/07-tarefas`, página 16 quadro 04 e `docs/design/tarefas-csv/` |
| Link compartilhável (público, sem login) | pronto | `ShareController`, `ShareService`; V8; web `/c/` | página "11 · Compartilhar" |
| Coach de fala e tendências | pronto | `SpeechCoach`, `CoachService`, `CoachController`; V14 | página 13, quadro 04 |
| Sentimento, engajamento e Coaching Trends semanal (Fase 1 do plano de paridade) | pronto no código, só testado com unitários e demo | sentimento no JSON do resumo (`MeetingSentiment`, `summary.sentiment_json`), engajamento em `SpeechCoach` (`VERSION` 2), `GET /api/meetings/{id}/engajamento`, `GET /api/me/coach/trends/semanal?semanas=N`; V16 | "20 · Sentimento e engajamento" (`docs/design/insights/`) |
| Equipes, convites, reuniões compartilhadas, `MeetingAccess`, renomear equipe e cancelar convite | pronto (web contra a API real só no demo) | `TeamController`, `TeamService`, `MeetingAccess`, `ScopeController`; V14; web `AccountExtras.tsx` | página 13, quadros 09 a 11, e página 16, quadro 03 |
| Integrações Notion, Trello e Slack | parcial (nunca testadas contra o serviço real) | `IntegrationController`, `IntegrationService`, `TokenCipher`, `OAuthStateService`, `provider/*Exporter`, `MeetingExportRepository` (envios guardados, `GET /api/meetings/{id}/exports`, aviso de "já enviado"); V13; web `IntegracoesView.tsx`, `ExportModal.tsx` | página 13, quadros 06, 07, 14 ("já enviado") e 17 (confirmar reenvio) |
| Webhooks de saída (reunião pronta, falhou, tarefas criadas) | parcial (nunca enviado a um destino real; a fila de entregas tem teste no Postgres, #126) | `WebhookController`, `WebhookService`, `WebhookDeliveryService`, `WebhookWorker`, `UrlGuard`, `SafeWebhookSender`, reenviar entrega com falha (`POST /api/webhooks/{id}/deliveries/{deliveryId}/retry`); V17; web `DeveloperCards.tsx` | "19 · Webhooks e MCP" e página 16, quadro 05 |
| Servidor MCP para Claude e ChatGPT (token pessoal, sem OAuth ainda) | parcial (nunca conectado a um cliente real) | `McpController`, `McpServer`, `McpTools`, `McpTokenService`, `McpTokenController`; V17; web `DeveloperCards.tsx` | "19 · Webhooks e MCP" |
| Agenda e robô de reunião (Ouvira Notetaker) | parcial (API, web e testes prontos; entrada real em Meet/Teams nunca testada; modo de ensaio com `BOT_TRIAL_URL`, #93; Zoom é stub) | `CalendarService`, `BotService`, `AgendaScheduler`, `provider/*CalendarProvider`, `BotInternalController`; `bot/`; fila de sessões no Postgres (#115); V18; web `AgendaView.tsx` | "18 · Agenda e robô" |
| Notas ao vivo (transcrição e notas durante a reunião, só planos pagos) | parcial (código e testes prontos; transcrição e notas nunca rodaram com a Groq de verdade) | `LiveMeetingService` (confere `LIVE_NOTES`, 402 no Grátis), `LiveTranscriptionService`, `LiveNotesService`; V25 a V27; extensão `live.ts`; web `LiveMeeting.tsx`; #137, #138, #142, #146, #177, #189, #210 | "23 · Reunião ao vivo" (`docs/design/reuniao-ao-vivo/`) |
| Extensão do Chrome | parcial (pacote da loja pronto, #92; ainda não publicada; carrega sem compactação; com Turnstile, build com `VITE_OUVIRA_TURNSTILE=1`) | `extension/src/*` (ao vivo em `live.ts`, #177) | página "Extensão" (`docs/design/extensao/`) e "21 · Extensão: Chrome Web Store" |
| Web (Next.js, export estático) | pronto no demo; parcial contra a API real | `web/` | páginas 01 a 23 |
| Deploy (docker-compose, Caddy, GitHub Actions, backup) | parcial (VPS Hostinger preparada em 12/12; GitHub Actions ainda sem secrets) | `infra/`, `.github/workflows/deploy.yml`, `docs/deploy.md` | — |
| Pipeline de treino de IA com os áudios aceitos | pendente | TODO em `TrainingConsentService` | — |
| Bloqueio por plano do robô, notas ao vivo e integrações completas | parcial (`LIVE_NOTES` é conferido nas notas ao vivo, #137; `BOT` e `INTEGRATIONS_FULL` existem em `Plan` e nenhum recurso os confere ainda) | `LiveMeetingService` | — |
| Gravador desktop, integração com o Arara | pendente | — | — |

## O que foi verificado e o que não foi

**Verificado**
- Testes unitários e de controller do `api/` (a contagem de cerca de 465 métodos `@Test` é a da rodada de 14/12; os PRs de 15/12 acrescentaram notas ao vivo, sessão, limite de envio, login por IP, cobrança fechada e isolamento). Rodam com `./mvnw verify` sem banco.
- Testes `*IT` no Postgres com pgvector existem (migrações do zero com `ddl-auto=validate`, fila sob concorrência, upload até DONE, Perguntar, compartilhar, beta, notas ao vivo, sair de todos os dispositivos, fila de webhooks #126, fila do robô #115, boas-vindas #95, envios e coach #134). Rodam no CI (`.github/workflows/ci.yml`) com `OUVIRA_IT=true`. Esta rodada de documentação não reexecutou nada; confira o último run do CI.
- Web: lint e build, e modo demo conferido pelos autores nas telas novas (ver `docs/plano-desenvolvimento.md`, entrada de 04/12/2026). A extensão tem testes empacotados com o esbuild do Vite (ao vivo, #177). Esta rodada não rodou lint nem build.

**Não verificado**
- Nenhuma execução real: Groq (Whisper, LLM, transcrição ao vivo e notas ao vivo) com chave, ffmpeg real, sherpa-onnx e modelo de embeddings na VM ARM. O modo de ensaio do robô (#93) também não rodou aqui.
- Notion, Trello e Slack contra os serviços de verdade (só testes com servidor simulado). Nenhum app OAuth foi criado ainda.
- E-mail por SMTP real (Oracle Email Delivery) e o agendamento da sexta às 17h em produção.
- Extensão de ponta a ponta com API real: captura da aba, permissão de microfone e CORS para `chrome-extension://<id>`.
- Web contra a API real nas telas novas (coach, equipes, integrações, sentimento e engajamento, reunião ao vivo, boas-vindas, sair de todos os dispositivos, exportar CSV): só no demo.
- A consulta SQL semanal do Coaching Trends só tem teste de integração (`CoachTrendsPostgresIT`, exige `OUVIRA_IT=true` e Postgres); não rodou fora do CI. Privacidade: a dona vê o engajamento e o sentimento de cada falante; membro de equipe vê só os agregados da reunião e a própria linha (falante com o seu nome).
- Conferência visual no navegador, contraste e responsivo das telas novas além do que o `plano-desenvolvimento.md` registra.
- Deploy na VM Oracle, backup e restore.

## Lacunas conhecidas

- **Planos e cobrança:** o checkout, o portal e o webhook nunca foram chamados contra o Stripe de verdade (só testes com eventos e assinatura gerados em código); os preços do Stripe precisam ser criados à mão (`api/README.md`). No beta sem `STRIPE_SECRET_KEY` o checkout fica fechado (#152): a API responde 409 e `/app/planos` avisa que os planos pagos abrem depois do beta; o gateway de demonstração só libera checkout sem cartão com `BILLING_DEMO_CHECKOUT=true`. A V15 não rodou num Postgres real nesta rodada (`SchemaMigrationIT` roda no CI com `OUVIRA_IT=true`). Equipe e Empresa só podem ser assinadas por quem é dona de uma equipe; as licenças vão para a dona e para os membros por ordem de entrada, e quem passa do número de licenças fica sem plano pago (não há tela de distribuição de licenças). Notas ao vivo exigem plano pago (`LIVE_NOTES`, 402 no Grátis, #137). O robô, o MCP e o CRM seguem sem bloqueio por plano (`BOT` e `INTEGRATIONS_FULL` ninguém confere). Não há e-mail avisando do rebaixamento: o aviso do áudio aparece só em `/app/planos`. Usuários antigos do Grátis com áudio de 1 ano só são ajustados quando mudam de plano.
- **Perguntar:** o histórico de perguntas fica guardado na API (`ask_history`, V21; `GET /api/ask/history`, `DELETE /api/ask/history/{id}`), e a web mostra as 20 mais recentes abaixo das sugestões, com apagar; as reuniões de equipe ficam fora da busca de propósito.
- **Treino de IA:** só o aceite e o registro existem.
- **Integrações:** sem renovação de token (Notion e Trello não expiram na configuração usada; Slack só se o rotation de tokens for ligado no app), o envio repetido para o mesmo destino pede confirmação (`409 EXPORT_ALREADY_SENT`, "Enviar de novo" na web) e sem fila de retentativa. Ver `docs/arquitetura-integracoes.md`.
- **Webhooks e MCP:** o MCP usa token pessoal (sem OAuth 2.1, então o login com um clique no Claude e no ChatGPT e o app do Zapier dependem de uma etapa futura); `perguntar` no MCP não enxerga reuniões de equipe; a fila de entregas tem teste no Postgres (#126) e o envio em si só passou por mock. Ver `docs/arquitetura-integracoes.md`.
- **Ids públicos:** a coluna UUID existe nas tabelas expostas (#163, V28). As rotas e respostas de reunião já usam esse id (#171); tarefa, equipe, webhook, token MCP, pergunta, robô e agenda ainda usam o número. Lista de espera e convites do beta não mudam.
- **Alertas** (`AdminAlertService`) deduplicam no banco (tabela `admin_alert`, V19); só quando o banco falha caem na memória, e aí reiniciar zera a janela.
- **Chrome Web Store:** a extensão ainda não está publicada (taxa única de desenvolvedor); hoje só pelo modo desenvolvedor. O zip e a ficha em PT-BR já existem (`npm run pack`, `docs/extensao-chrome-web-store.md`, #92). Sem `NEXT_PUBLIC_EXTENSION_URL`, o app avisa que a extensão ainda não foi publicada e oferece importar o áudio; com ela, mostra o link de instalação. Em produção a variável só vale depois de entrar no `deploy-web.yml` (ver "O que o dono precisa providenciar").
- **Google client id:** `extension/src/config.ts` tem placeholder; sem ele "Entrar com Google" só funciona no demo. Com o Turnstile ligado na API, a extensão precisa ser construída com `VITE_OUVIRA_TURNSTILE=1`: ela abre `/extensao/captcha/` do web para pegar o token (`extension/README.md`).
- **Turnstile e SMTP:** sem `TURNSTILE_SECRET` a API aceita qualquer captcha; sem `SMTP_HOST` os e-mails (inclusive o código de login) só vão para o log.
- **Modelos ONNX:** o `model.onnx` e o `tokenizer.json` do embedder (paraphrase-multilingual-MiniLM-L12-v2) e os modelos do sherpa-onnx vêm na imagem Docker (`/opt/embeddings` e `/opt/sherpa`, #153); o compose de produção repassa `OUVIRA_EMBEDDING_ENABLED` (#159) e o padrão continua false. Com ela desligada vale o `FakeEmbedder`, que não serve em produção.
- **Reuniões antigas:** com o embedder ONNX ligado, o `ChunkBackfill` indexa para o Perguntar, 5 a cada 5 minutos, as reuniões sem trechos ou de outro modelo; com o `FakeEmbedder` ele não faz nada.
- **Robô de reunião:** os seletores do Meet e do Teams e o áudio via PulseAudio nunca foram exercitados em reunião real; os provedores Google e Outlook só passaram por servidor simulado; o Dockerfile do `bot/` não foi construído (sem Docker no ambiente de desenvolvimento) e os testes `BotQueuePostgresIT` só rodam com `OUVIRA_IT` (#115). Há um modo de ensaio (`BOT_TRIAL_URL`, #93, roteiro em `docs/robo-primeiro-teste.md`) que ainda não rodou numa chamada real. O outro roteiro está em `docs/arquitetura-integracoes.md`, "Como validar o robô".
- **VPS Hostinger:** dividida com outros sites (8 GB); limites de memória menores que os planejados para a Oracle.

## O que o dono precisa providenciar (sem valores aqui)

| Item | Para que serve | Variável ou lugar |
|---|---|---|
| VPS Hostinger (KVM 2) | hospedar a API | `docs/deploy.md` |
| Chave da Groq | Whisper e LLM | `GROQ_API_KEY` |
| Segredos de `.env` | JWT e banco | `JWT_SECRET`, `DB_PASSWORD`, `CODE_PEPPER` (`openssl rand -hex 32`) |
| OAuth Client ID do Google (tipo Web) | login Google no web e na extensão | `GOOGLE_CLIENT_ID`, `VITE_GOOGLE_CLIENT_ID`, `NEXT_PUBLIC_*` do web |
| Site key e secret do Cloudflare Turnstile | captcha no login por e-mail | `TURNSTILE_SECRET` e a chave pública no web |
| Oracle Email Delivery (SMTP e remetente aprovado) | códigos de login, recap, resumo da semana | `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD`, `MAIL_FROM` |
| Chave de cifragem das integrações | tokens do Notion, Trello e Slack | `INTEGRATIONS_ENC_KEY` (`openssl rand -base64 32`; guardar, trocar derruba as conexões) |
| App público no Notion | exportar para o Notion | `NOTION_CLIENT_ID`, `NOTION_CLIENT_SECRET` |
| Power-Up do Trello | exportar para o Trello | `TRELLO_API_KEY` |
| App do Slack | exportar para o Slack | `SLACK_CLIENT_ID`, `SLACK_CLIENT_SECRET` |
| App OAuth do Google Calendar e app do Microsoft Entra | agenda e robô | `GOOGLE_OAUTH_CLIENT_ID/SECRET`, `MS_OAUTH_CLIENT_ID/SECRET` (passo a passo em `api/README.md`) |
| Segredo do robô | API e contêiner `bot` | `BOT_API_TOKEN` (`openssl rand -hex 32`) |
| Modelos ONNX | embeddings e diarização | `OUVIRA_EMBEDDING_ENABLED`, `OUVIRA_EMBEDDING_MODELS_DIR`, `OUVIRA_DIARIZATION_ENABLED` (o `Dockerfile` baixa os do sherpa e o de embeddings) |
| Subdomínio (DuckDNS ou domínio) e Cloudflare Pages | DNS e front | `docs/deploy.md`, `CORS_ORIGINS`, `PUBLIC_API_URL`, `APP_URL` |
| E-mail de contato | link "Contato" do rodapé da landing, suporte do app e rodapé dos e-mails | `NEXT_PUBLIC_CONTACT_EMAIL` e `MAIL_CONTACT` (sem elas, `contato@matosstudio.tech`, #107 e #109); em produção, acrescentar `NEXT_PUBLIC_CONTACT_EMAIL: ${{ vars.WEB_CONTACT_EMAIL }}` ao `deploy-web.yml` e criar a variável `WEB_CONTACT_EMAIL` no GitHub |
| Conta de desenvolvedor da Chrome Web Store | publicar a extensão e ligar o link no app | taxa única; depois, `NEXT_PUBLIC_EXTENSION_URL` com o link da loja: acrescentar `NEXT_PUBLIC_EXTENSION_URL: ${{ vars.WEB_EXTENSION_URL }}` ao `deploy-web.yml` e criar a variável `WEB_EXTENSION_URL` no GitHub |
| Secrets do GitHub (SSH da VM, `PROD_ENV`) | deploy | `docs/deploy.md`, seção 6 |
| `ADMIN_EMAIL` / `ADMIN_EMAILS` | alertas e `/api/admin/**` | variáveis da API |
| Conta Stripe (modo de teste, depois produção), 3 produtos com 6 preços, webhook | cobrar os planos pagos | `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `STRIPE_PRICE_*` (passo a passo em `api/README.md`) |
| CNPJ ou MEI e nota fiscal de serviço | receber de clientes como empresa (ver item 11 do plano de paridade) | fora do código |

Nunca commitar valores: use o `.env` da VM e os secrets do GitHub.

## Próximos passos sugeridos

1. Subir a stack na VPS (`docs/deploy.md`), com Groq, SMTP e modelos ONNX; fazer um teste real do fluxo extensão → DONE, inclusive uma reunião ao vivo num plano pago.
2. Criar os três apps de integração e testar um envio de cada.
3. Criar a conta Stripe em modo de teste, os produtos e preços, e testar o fluxo `/app/planos` → pagamento → webhook → áudio liberado. No beta o checkout segue fechado até existir `STRIPE_SECRET_KEY` (#152).
4. Colar no `Ouvira.figcraft` os quadros das páginas 16 a 23 (`quadro.svg` de cada pasta em `docs/design/`).
5. Publicar a extensão (o zip já sai com `npm run pack`, #92) e ligar o link no app com `NEXT_PUBLIC_EXTENSION_URL` (variável `WEB_EXTENSION_URL` no `deploy-web.yml`).
