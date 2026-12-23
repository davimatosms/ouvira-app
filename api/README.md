# Ouvira API

Spring Boot 3.5 (Java 21), em camadas MVC: `controller` (HTTP), `service` (regras), `repository` (Spring Data JPA), `model` (entidades), `dto`, `config`, `exception` (erros em PT-BR) e `provider` (interfaces `SpeechToText`, `Diarizer`, `LlmClient`). A "view" é o `web/`; a API só responde JSON.

## Rodar
```bash
docker compose -f infra/docker-compose.yml up db      # Postgres 16 + pgvector
cd api && ./mvnw spring-boot:run                      # perfil local (padrão)
./mvnw verify                                         # testes (não precisam de banco)
OUVIRA_IT=true ./mvnw verify                          # + integração no Postgres (DB_URL, DB_USER, DB_PASSWORD)
```
Antes de subir: `cp infra/.env.example infra/.env` e troque cada `<TROQUE>` por `openssl rand -hex 32`; exporte `DB_PASSWORD` (= `POSTGRES_PASSWORD`) e `JWT_SECRET` para rodar a API fora do Docker.

As migrações Flyway (`src/main/resources/db/migration`) rodam na subida. Stack completa: `docker compose -f infra/docker-compose.yml --env-file infra/.env up --build`. Produção (VM Oracle): `docs/deploy.md`.

## Variáveis
| Variável | Local (padrão) | Obs. |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/ouvira` | obrigatória no perfil `prod` |
| `DB_USER` / `DB_PASSWORD` | `ouvira` / sem padrão | `DB_PASSWORD` obrigatória (use a de `infra/.env`) |
| `CORS_ORIGINS` | `http://localhost:3000` | origens separadas por vírgula; aceita padrões como `https://*.ouvira.pages.dev` |
| `PUBLIC_API_URL` | `http://localhost:8080` | URL pública da API (callbacks de OAuth, descadastro do resumo da semana) |
| `APP_URL` | `http://localhost:3000` | URL do front; base dos links dos e-mails, incluindo a confirmação da lista de espera (`/lista-de-espera/confirmar/?token=`) |
| `JWT_SECRET` | sem padrão | HS256, mínimo 32 caracteres; obrigatória (gere com `openssl rand -hex 32`) |
| `CODE_PEPPER` | vazio (usa `JWT_SECRET`) | pepper do HMAC dos códigos de login |
| `GOOGLE_CLIENT_ID` | vazio | client id OAuth Web do Google; vazio desativa o login Google |
| `TURNSTILE_SECRET` | vazio | vazio aceita qualquer captcha (dev) |
| `SMTP_HOST` / `SMTP_PORT` / `SMTP_USER` / `SMTP_PASSWORD` | vazio / `587` | com host: envio real (Oracle Email Delivery); sem host: o código aparece no log |
| `MAIL_FROM` | `Ouvira <contato@ouvira.app>` | remetente (precisa ser um sender aprovado no SMTP). Passo a passo para `contato@ouvira.app` em `docs/deploy.md` |
| `MAIL_CONTACT` | `ajuda@ouvira.app` | endereço de ajuda no rodapé dos e-mails em HTML |
| `AUDIO_DIR` | `./data/audio` | pasta do áudio: espera o processamento e depois fica guardado (Opus/Ogg) até o prazo de retenção ou até a pessoa apagar |
| `AUDIO_RETENTION_DAYS_FREE` / `AUDIO_RETENTION_DAYS` | `7` / `365` | dias que o áudio fica guardado na conta no plano Grátis / nos planos pagos; um job diário (`AUDIO_PURGE_CRON`, padrão 03:30) apaga os vencidos e mantém a transcrição |
| `TRAINING_CONSENT_VERSION` | `2026-12-04` | versão do texto de aceite de treino de IA; mude ao alterar o texto (gravada como prova) |
| `MONTHLY_MINUTES` (ou `PLAN_FREE_MINUTES`) | `300` | minutos de áudio por mês no plano Grátis (upload e `usage.minutesLimit` de `/api/me`) |
| `PLAN_PRO_MINUTES` / `PLAN_EQUIPE_MINUTES` / `PLAN_EMPRESA_MINUTES` | `1200` / `2400` / `6000` | minutos por mês dos planos pagos (por pessoa; nas equipes, por licença) |
| `STRIPE_SECRET_KEY` | vazio | com chave: cobrança real pelo Stripe; vazio: gateway de demonstração |
| `BILLING_DEMO_CHECKOUT` | `false` | só vale sem `STRIPE_SECRET_KEY`: `true` (dev e demo) deixa o checkout de demonstração ativar o plano sem cobrar; `false` (produção no beta) fecha o checkout com `409` |
| `STRIPE_WEBHOOK_SECRET` | vazio | segredo do endpoint do webhook (`whsec_...`); sem ele todo webhook é recusado |
| `STRIPE_PRICE_PRO_MENSAL` / `_PRO_ANUAL` / `_EQUIPE_MENSAL` / `_EQUIPE_ANUAL` / `_EMPRESA_MENSAL` / `_EMPRESA_ANUAL` | vazio | ids dos preços (`price_...`) criados no Stripe; plano sem id responde 400 no checkout |
| `DAILY_MINUTES_PER_USER` | `120` | teto diário de áudio por usuário (403 ao passar), para ninguém consumir a cota de todos. Conta o que já foi enviado no dia (inclusive de reunião apagada, salvo a que falhou) e o que o robô está gravando; o envio de arquivo também recusa o que passaria do limite do mês, contando a fila |
| `APP_URL` | `http://localhost:3000` | base do link do e-mail "reunião pronta" (`/app/reuniao?id=`) |
| `OUVIRA_TIMEZONE` | `America/Sao_Paulo` | fuso do "dia" do usuário, do reset mensal e dos textos da previsão |
| `GROQ_STT_AUDIO_PER_HOUR` / `GROQ_STT_AUDIO_PER_DAY` | `1800` / `28800` | cota de áudio do Whisper (segundos). A Groq mede a hora em janela móvel |
| `GROQ_STT_AUDIO_PER_DAY_ALERT` | `7200` | cota diária de áudio usada só no alerta ao admin (não segura job) |
| `GROQ_STT_RPM` / `GROQ_STT_RPD` | `10` / `100` | pedidos de transcrição por minuto e por dia (o diário entra no alerta) |
| `OUVIRA_GROQ_LIVERESERVEREQUESTSPERDAY` | `40` | pedidos de transcrição do dia que o ao vivo não usa (ficam para as gravadas) |
| `GROQ_LLM_TPD` (e `_TPM`, `_RPM`, `_RPD`) | `200000` (`8000`, `30`, `1000`) | cota do LLM; todos os limites ficam em `ouvira.groq.limits.*` |
| `OUVIRA_AUDIO_FFMPEG_ENABLED` | `false` | `true` usa ffmpeg/ffprobe (`FFMPEG_PATH`, `FFPROBE_PATH`); `false` usa conversor falso |
| `GROQ_API_KEY` | vazio | com chave: transcrição real (Whisper na Groq); vazio: `SpeechToText` falso |
| `GROQ_STT_MODEL` | `whisper-large-v3` | modelo de transcrição |
| `GROQ_STT_FALLBACK_MODEL` | `whisper-large-v3-turbo` | segundo modelo, com cota própria: ao vivo usa ele primeiro; gravadas usam quando o principal recusa. Vazio desliga |
| `DEEPGRAM_ENABLED` / `DEEPGRAM_API_KEY` | `false` / vazio | com os dois: transcrição e falantes pela Deepgram (Nova-3, `mip_opt_out=true`), na frente da Groq e do sherpa, que viram reserva se a Deepgram falhar. O resumo continua na Groq |
| `DEEPGRAM_MODEL` / `DEEPGRAM_LANGUAGE` | `nova-3` / `pt-BR` | modelo e idioma da Deepgram |
| `OUVIRA_DIARIZATION_ENABLED` | `false` | `true` ativa o sherpa-onnx, se os modelos existirem |
| `OUVIRA_DIARIZATION_MODELS_DIR` / `OUVIRA_DIARIZATION_LIBS_DIR` | `/opt/sherpa/models` / `/opt/sherpa/libs` | modelos e jars do sherpa-onnx |
| `SPRING_PROFILES_ACTIVE` | `local` | `prod` em produção (logs em JSON, uma linha por evento, com `requestId`/`jobId`/`meetingId`) |
| `BETA_INVITE_ONLY` | `false` | `true` = só cria conta quem tem convite (beta fechado); quem já tem conta continua entrando |
| `BETA_INVITE_DAYS` | `14` | validade do convite em dias |
| `OUVIRA_WEEKLY_ENABLED` | `true` | resumo da semana: sextas, 17h no `OUVIRA_TIMEZONE` (o link de descadastro usa `PUBLIC_API_URL`) |
| `ADMIN_EMAIL` | vazio | recebe os alertas (job que falhou de vez, cota diária da Groq); vazio = só log |
| `ADMIN_EMAILS` | vazio (= `ADMIN_EMAIL`) | e-mails com acesso a `/api/admin/**`, separados por vírgula |
| `ALERT_DEDUP_WINDOW` | `PT6H` | o mesmo alerta sai no máximo uma vez nessa janela (memória; reiniciar zera) |
| `ALERT_GROQ_DAILY_THRESHOLD` | `0.8` | fração da cota diária da Groq que dispara o alerta |
| `INTEGRATIONS_ENC_KEY` | vazio | 32 bytes em base64 (`openssl rand -base64 32`); cifra (AES-GCM) os tokens do Notion, Trello e Slack. Vazia ou inválida: todas as integrações aparecem como indisponíveis |
| `NOTION_CLIENT_ID` / `NOTION_CLIENT_SECRET` | vazio | integração pública do Notion; sem eles o Notion fica indisponível |
| `TRELLO_API_KEY` | vazio | chave do Power-Up do Trello; sem ela o Trello fica indisponível |
| `SLACK_CLIENT_ID` / `SLACK_CLIENT_SECRET` | vazio | app do Slack; sem eles o Slack fica indisponível |
| `GOOGLE_OAUTH_CLIENT_ID` / `GOOGLE_OAUTH_CLIENT_SECRET` | vazio | OAuth da agenda Google (escopo `calendar.events.readonly`); sem eles o Google Calendar fica indisponível. Não é o `GOOGLE_CLIENT_ID` do login |
| `MS_OAUTH_CLIENT_ID` / `MS_OAUTH_CLIENT_SECRET` | vazio | app do Microsoft Entra para o Outlook (Graph `Calendars.Read`); sem eles o Outlook fica indisponível |
| `BOT_API_TOKEN` | vazio | segredo compartilhado com o contêiner `bot` (cabeçalho `X-Bot-Token`); vazio: `/api/internal/bot/**` responde 503 |
| `BOT_MAX_CONCURRENT` | `2` | robôs ao mesmo tempo; o excedente espera até 3 min e depois recebe o aviso "sem vaga" |
| `CALENDAR_DEMO_ENABLED` | `false` (`true` no perfil `local`) | liga a agenda de demonstração (sem OAuth), só para desenvolver |

## Endpoints
- `POST /api/waitlist` `{ "email": "...", "source": "opcional" }`: `201 {"status":"ok"}`; `200` se já existe; `400` e-mail inválido; `429` acima de 5 por minuto por IP.
- `GET /api/waitlist/confirm?token=...`: com `Accept: application/json`, marca `confirmed_at` e responde `200 {"status":"ok"}` (`404` se o token não existe). Aberto direto no navegador (`Accept: text/html`, links de e-mails antigos), responde `303` para a página `APP_URL/lista-de-espera/confirmar/?token=...`, que confirma e mostra o resultado. O e-mail de confirmação (HTML + texto, `templates/email/lista-espera.*`) já aponta para essa página.
- Login (ver `docs/api-contrato.md`): `POST /api/auth/google`, `POST /api/auth/email/start`, `POST /api/auth/email/verify`, `POST /api/auth/logout`; conta: `GET|PATCH|DELETE /api/me` (o `DELETE` cancela a assinatura antes de apagar; se falhar, `409` e nada é apagado). Demais rotas exigem `Authorization: Bearer <jwt>` (HS256, 30 dias; principal `AuthUser(id, email)`).
- Códigos por e-mail: 6 dígitos, validade de 10 min, 5 tentativas, uso único, reenvio após 60 s e no máximo 5 por hora por e-mail (429). Só o HMAC é guardado.
- CORS: `CORS_ORIGINS` aceita várias origens; a extensão do Chrome precisa entrar como `chrome-extension://<id>`.

Sem `SMTP_HOST`, os e-mails (confirmação e código de login) são só escritos no log.
- Reuniões (exigem login; reunião de outra pessoa responde `404`):
  - `POST /api/meetings` (multipart `file`, `title`, `type`, `source`): `201 {id, status, queuePosition, etaText}`. Aceita mp3, m4a, wav, webm, ogg e mp4 até 500 MB; `403` se passar do limite mensal.
  - `GET /api/meetings?q=&status=&limit=&before=`: até `limit` reuniões (1 a 100, padrão 50), mais novas primeiro. Se houver mais, o cabeçalho `X-Next-Cursor` traz o id público UUID para o próximo `before`. `400` se o limite está fora da faixa ou se `before` não é uma reunião da pessoa. `GET|PATCH|DELETE /api/meetings/{id}`.
  - `POST /api/meetings/{id}/reprocess`: `202`, só se `FAILED` e o áudio ainda existir.
  - `GET /api/meetings/{id}/audio`: áudio guardado, só do dono (`404` para outra pessoa, sem áudio ou vencido), com `Range` (`206`) e `Content-Type` correto. **Só nos planos pagos: no Grátis responde `402` com `code: "PLAN_REQUIRED"`** e a mensagem "Ouvir de novo é do plano Pro...". `DELETE /api/meetings/{id}/audio`: `204`, apaga só o áudio (sempre permitido, em qualquer plano). `GET /api/meetings/{id}` traz `audioAvailable`, `audioExpiresAt` e `playbackAllowed` (o plano da dona deixa ouvir de novo).
  - `GET /api/meetings/{id}/events`: SSE `{status, step, progress}` (consulta a cada 2 s, fecha em `DONE` ou `FAILED`).
- Aceite de treino de IA (opcional, desligado por padrão): `GET|PUT /api/me/training-consent` (`{accepted, acceptedAt, version, currentVersion}`; `PUT {accepted, version}`). Cada aceite e revogação vai para `training_consent_event`; revogar marca `meeting.training_excluded_at` (ainda não há pipeline de treino: o TODO está em `TrainingConsentService`).
- Detalhe da reunião (`GET /api/meetings/{id}`), campos do relatório: `topics: [{title, startSec, endSec}]`, `openQuestions: [string]` e `speakerStats: [{label, seconds, percent, turns}]` (`label` = `speakers[].label`; `percent` com uma casa decimal sobre o tempo total de fala; `turns` = vezes em que a palavra passou ao falante). Tópicos e perguntas vêm do mesmo pedido do resumo à Groq (sem chamada extra); reuniões antigas devolvem listas vazias. `speakerStats` é calculado na leitura, então vale para reuniões antigas também.
- Preferências de e-mail (login): `GET /api/me/preferences` e `PUT /api/me/preferences` com `{notifyEmail, recapEmail, weeklyEmail}` (booleanos, todos opcionais no PUT; o que faltar fica como está), resposta com os três. Padrão: tudo `true`.
- `GET /api/public/unsubscribe?token=...` (sem login): desliga o `weeklyEmail` de quem recebeu o link no resumo da semana e responde uma página HTML curta (`400` token inválido). O token é `<id>.<HMAC-SHA256>` assinado com `JWT_SECRET`, sem validade.
- Tarefas: `POST /api/meetings/{id}/tasks`, `GET /api/tasks?done=`, `PATCH /api/tasks/{id}`.
- Perguntar (RAG, exige login): `POST /api/ask` `{ "question": "..." }` (até 500 caracteres) responde `200 {answer, citations: [{meetingId, meetingTitle, startSec, quote}]}`. Só busca nas reuniões de quem pergunta (`chunk.owner_id`). Busca híbrida (pgvector + `tsvector` 'portuguese', Reciprocal Rank Fusion), resposta da Groq via `LlmClient`; as citações vêm dos trechos encontrados, nunca do modelo. Sem trechos, responde "Não encontrei nada..." sem gastar cota. `400` pergunta vazia ou grande, `429` mais de 6 por minuto por usuário (`ASK_RATE_LIMIT_PER_MINUTE`) ou limite da Groq, `503` quando as perguntas já usaram 80% dos tokens diários (`ASK_MAX_DAY_FRACTION`; o resto é do resumo), `502` falha do LLM.
  - Indexação: ao fim do pipeline (`ChunkIndexer`), os trechos da transcrição viram `chunk` (~600 caracteres) com embedding de 384 dimensões; falhar ao indexar não derruba a reunião. O `ChunkBackfill` reindexa sozinho as reuniões que ainda não têm trechos do modelo atual (ex.: ao trocar o embedder falso pelo real).
  - Embeddings: `Embedder`. Com `OUVIRA_EMBEDDING_ENABLED=true` e `model.onnx` + `tokenizer.json` (paraphrase-multilingual-MiniLM-L12-v2 exportado para ONNX) em `OUVIRA_EMBEDDING_MODELS_DIR` (`/opt/embeddings`), usa ONNX Runtime na JVM (`OnnxEmbedder`). A imagem Docker já baixa os dois arquivos para `/opt/embeddings` (revisão fixa e sha256 conferido); falta só ligar a flag. `OnnxEmbedderIntegrationTest` roda com o modelo real quando `EMBEDDING_MODELS_DIR` aponta para a pasta. Sem isso vale o `FakeEmbedder` (palavras em comum, só para dev e testes).
- `GET /actuator/health`.

## Planos e cobrança (V15)

Quatro planos (`enum Plan`): Grátis, Pro (R$ 39 mensal, R$ 29 no anual), Equipe (R$ 59 / R$ 45, mínimo de 3 licenças) e Empresa (R$ 89 / R$ 69, mínimo de 10), por usuário por mês. Minutos por mês e retenção do áudio vêm da configuração (`PlanCatalog`: Grátis 300 min e 7 dias; Pro 1.200; Equipe 2.400 por licença; Empresa 6.000; pagos guardam o áudio por 365 dias). O `PlanService` é o único lugar que decide o que a pessoa pode fazer (`has(userId, Entitlement)`): vale o plano mais forte entre a assinatura pessoal (Pro) e as de equipes em que ela tem licença (`seat_assignment`). Assinatura `em_atraso` (pagamento falhou) ainda dá o plano enquanto o Stripe tenta cobrar; `cancelada` e `incompleta` não.

- `GET /api/plans` (público): `[{code, name, priceMonthlyCents, priceAnnualCents, minSeats, monthlyMinutes, audioRetentionDays, audioReplay, entitlements}]`.
- `GET /api/me/subscription`: `{plan, planName, source (PESSOAL|EQUIPE|null), teamId (UUID da equipe, ou null), interval, status, seats, seatsUsed, currentPeriodEnd, cancelAtPeriodEnd, canManage, monthlyMinutes, minutesUsed, audioRetentionDays, audioReplay, entitlements, audioNotice, provider}`.
- `POST /api/billing/checkout {plan: PRO|EQUIPE|EMPRESA, interval: "mensal"|"anual", seats?, teamId?}` devolve `{url}` do pagamento. Equipe e Empresa exigem `teamId` (UUID da equipe) de uma equipe da própria pessoa e `seats` maior ou igual ao mínimo. `409` se já há assinatura ativa (use o portal). A assinatura só é criada quando o webhook chega.
- `POST /api/billing/portal` devolve `{url}` do portal do cliente (trocar cartão, mudar licenças, cancelar, faturas).
- `POST /api/billing/webhook` (público; segurança = assinatura `Stripe-Signature` sobre o corpo cru, `400` se inválida): trata `checkout.session.completed`, `customer.subscription.updated`, `customer.subscription.deleted` e `invoice.payment_failed`. Idempotente (`billing_event`). Outros tipos são ignorados com `200`.
- Áudio e plano: ao mudar de plano, o `AudioService.applyPlanRetention` recalcula `audio_expires_at` das reuniões: pago estende para 1 ano a contar da gravação; voltar ao Grátis encurta para 7 dias **a partir de agora** e grava `app_user.audio_shortened_at`, que vira o `audioNotice` de `/api/me/subscription`.
- Sem `STRIPE_SECRET_KEY` entra o `FakeBillingProvider`; o webhook fica desligado. Com `BILLING_DEMO_CHECKOUT=true` (dev e demo), o checkout ativa o plano na hora, sem cartão. Sem essa flag (padrão, produção no beta), o checkout responde `409` com "Os planos pagos abrem depois do beta..." e ninguém ganha plano pago sem pagar.
- `GET /api/billing/status`: `{checkoutOpen, message}`. Com o checkout fechado, a página de planos troca os botões de assinar por esse aviso.

### Configurar o Stripe (modo de teste primeiro)

1. Crie a conta em stripe.com/br e fique no **modo de teste** (chave `sk_test_...`). Virar para produção exige CNPJ ou conta de pessoa física ativada, como em `docs/plano-paridade-readai.md`, item 11.
2. **Produtos e preços** (Catálogo de produtos): crie três produtos, Ouvira Pro, Ouvira Equipe e Ouvira Empresa. Em cada um, dois preços **recorrentes em BRL, por unidade** (a quantidade é o número de licenças): mensal e anual. Valores por usuário: Pro 39 / 29 por mês; Equipe 59 / 45; Empresa 89 / 69. No preço anual, o Stripe pede o valor por ano: 348 (29 x 12), 540 (45 x 12) e 828 (69 x 12). Copie cada `price_...` para `STRIPE_PRICE_PRO_MENSAL`, `STRIPE_PRICE_PRO_ANUAL`, `STRIPE_PRICE_EQUIPE_MENSAL`, `STRIPE_PRICE_EQUIPE_ANUAL`, `STRIPE_PRICE_EMPRESA_MENSAL` e `STRIPE_PRICE_EMPRESA_ANUAL`.
3. **Chave secreta:** Desenvolvedores, Chaves da API, `sk_test_...` em `STRIPE_SECRET_KEY` (só no `.env` da VM ou nos secrets do GitHub; nunca no repositório).
4. **Webhook:** Desenvolvedores, Webhooks, adicionar endpoint `https://<api>/api/billing/webhook` com os eventos `checkout.session.completed`, `customer.subscription.updated`, `customer.subscription.deleted` e `invoice.payment_failed`. Copie o "Segredo de assinatura" (`whsec_...`) para `STRIPE_WEBHOOK_SECRET`. Em desenvolvimento local: `stripe listen --forward-to localhost:8080/api/billing/webhook` mostra o `whsec_...` temporário.
5. **Portal do cliente:** Configurações, Billing, Portal do cliente: ligue atualizar forma de pagamento, ver faturas e cancelar assinatura (e, se quiser, mudar a quantidade de licenças).
6. Teste com o cartão `4242 4242 4242 4242`: assine na página `/app/planos/`, confira `GET /api/me/subscription` e o player do áudio liberado. Reenvie um evento pelo painel e veja que ele não duplica nada. Só depois troque para as chaves `sk_live_...` e recrie preços e webhook em produção.

Impostos e nota fiscal não estão cobertos; veja os custos e a formalização no item 11 do plano de paridade.

## Integrações: enviar tarefas e resumo (Notion, Trello, Slack)
O usuário conecta o serviço uma vez e depois envia, de cada reunião pronta, as **tarefas pendentes** (uma página ou card por tarefa) ou o **resumo** (uma página, um card ou uma mensagem). Cada serviço é um `TaskExporter` em `provider/` (`NotionExporter`, `TrelloExporter`, `SlackExporter`). Os tokens ficam cifrados com AES-256-GCM (`INTEGRATIONS_ENC_KEY`, amarrados ao usuário e ao serviço) na tabela `integration` (V13); toda consulta filtra pelo dono. Sem as variáveis de um serviço, ele aparece com `available: false` e a API segue normal (as rotas dele respondem `503` com `code: INTEGRATION_UNAVAILABLE`).

Rotas (todas com `Authorization: Bearer`, menos o callback). `{tipo}` é `notion`, `trello` ou `slack`:
- `GET /api/integrations`: os três serviços, `[{tipo, name, available, connected, account, connectedAt}]`.
- `GET /api/integrations/{tipo}/connect`: `{url}`; o front manda o usuário para essa URL.
- `GET /api/integrations/{tipo}/callback?code&state` (Notion e Slack, **público**: o usuário vem do `state` assinado, que vale 10 min): grava o token e responde `302` para `APP_URL/app/integracoes?tipo={tipo}&status=ok|negado|erro`.
- `POST /api/integrations/trello/token` `{token}` (Trello): o Trello devolve o token no fragmento da URL (`APP_URL/app/integracoes?tipo=trello#token=...`); o front lê o fragmento e o envia aqui. Responde o mesmo objeto do `GET /api/integrations`.
- `DELETE /api/integrations/{tipo}`: `204`, idempotente (apaga o token do Ouvira; para revogar de vez, remova o app nas configurações do serviço).
- `GET /api/integrations/{tipo}/targets`: `[{id, name, detail}]`; databases do Notion, listas do Trello (`detail` = quadro) ou canais públicos do Slack.
- `POST /api/meetings/{id}/export` `{tipo, targetId, conteudo: "tarefas"|"resumo", reenviar?}`: `{tipo, conteudo, created, url}` (`url` é nula no Slack). `404` reunião de outra pessoa, `409` reunião não pronta, serviço não conectado ou envio igual já feito (código `EXPORT_ALREADY_SENT`; mande `reenviar: true` para confirmar), `400` sem tarefas pendentes/sem resumo.
- Erros do serviço externo: `409` com `code: INTEGRATION_RECONNECT` (token revogado ou vencido: conectar de novo), `429` limite do serviço, `400` destino inexistente, `502` falha ou tempo esgotado.

Callback da API (`PUBLIC_API_URL` + `/api/integrations/{tipo}/callback`) precisa ser a URL pública da API; Notion e Slack exigem `https` em produção.

### Criar os apps (todos gratuitos)
Gere antes a chave de cifragem: `export INTEGRATIONS_ENC_KEY=$(openssl rand -base64 32)` e **guarde-a**: se mudar, os usuários precisam conectar de novo.

**Notion** (integração pública)
1. Em https://www.notion.so/profile/integrations clique em **New integration**, tipo **Public**.
2. Em *Redirect URIs* coloque `https://SUA-API/api/integrations/notion/callback`. Preencha nome (Ouvira), site e links de privacidade/termos (`/privacidade` e `/termos` do site).
3. Capacidades: ler e inserir conteúdo (*Read content*, *Insert content*); não precisa de dados de usuário.
4. Copie *OAuth client ID* e *OAuth client secret* para `NOTION_CLIENT_ID` e `NOTION_CLIENT_SECRET`.
5. Na tela de autorização o usuário escolhe quais páginas/databases compartilhar com o Ouvira; só essas aparecem em `targets`.

**Trello**
1. Em https://trello.com/power-ups/admin crie um **Power-Up** (ou "New") com seu workspace; não precisa publicá-lo.
2. Na aba *API key*, gere a chave e copie para `TRELLO_API_KEY`.
3. Em *Allowed origins* adicione a origem do front (ex.: `https://app.ouvira.pages.dev` e `http://localhost:3000`), para o Trello aceitar a URL de retorno.
4. O segredo da chave não é usado; o usuário autoriza e o token vem no fragmento da URL de retorno.

**Slack**
1. Em https://api.slack.com/apps clique em **Create New App > From scratch**, escolha o workspace de desenvolvimento.
2. *OAuth & Permissions*: em *Redirect URLs* adicione `https://SUA-API/api/integrations/slack/callback` (o Slack exige `https`; em dev local use um túnel como ngrok/cloudflared e `PUBLIC_API_URL` apontando para ele).
3. Em *Bot Token Scopes* adicione `chat:write`, `chat:write.public` (postar sem convidar o app) e `channels:read` (listar os canais).
4. Em *Basic Information* copie *Client ID* e *Client Secret* para `SLACK_CLIENT_ID` e `SLACK_CLIENT_SECRET`.
5. Para outros workspaces instalarem, ative **Manage Distribution > Activate Public Distribution** (gratuito, sem publicar no diretório).
## Agenda e robô (Ouvira Notetaker, V18)

O robô entra sozinho nas reuniões da agenda (Google Meet e Teams), grava e manda o áudio para o pipeline normal. Arquitetura, diagrama e roteiro de validação: `docs/arquitetura-integracoes.md`. Zoom: não implementado (`ZoomBot` é um stub); o Zoom exige token OBF e revisão de app desde 2026.

Endpoints (login):
- `GET /api/calendar/connections`, `GET /api/calendar/{tipo}/connect` (`{url}`), `GET /api/calendar/{tipo}/callback` (público, volta para `APP_URL/app/agenda?tipo=&status=ok|negado|erro`), `DELETE /api/calendar/{tipo}`, `POST /api/calendar/sync`. `tipo`: `google`, `outlook` (e `demo` se ligado). Cada conexão traz `syncedUntil`, até onde a agenda foi lida: 45 dias à frente, com uma leitura completa por dia (as outras são incrementais).
- `GET /api/calendar/events` (próximas reuniões com link e estado do robô) e `PATCH /api/calendar/events/{id}` `{autoJoin: true|false|null}`.
- `GET|PUT /api/bot/settings` `{rule: TODAS|ORGANIZO|EXTERNOS|NENHUMA}`, `POST /api/bot/join` `{meetingUrl}` (201), `GET /api/bot/sessions`, `GET|DELETE /api/bot/sessions/{id}`.
- Push (públicos): `POST /api/public/calendar/google/push` e `/microsoft/push`. O polling a cada 60 s cobre quem não receber push.
- Interno (bot, `X-Bot-Token`): `POST /api/internal/bot/claim`, `/sessions/{id}/status`, `/sessions/{id}/audio`, `/sessions/{id}/opt-out`.

**Limites do robô:** ao entregar a sessão (`claim`), `maxMinutes` é o menor entre a duração do evento, `BOT_MAX_DURATION_MINUTES`, 118 min (o pipeline aceita 2 h) e o que resta do limite mensal do plano e do diário (o do dia em que a reunião começa). Outra reunião em que o robô está pela mesma pessoa reserva a duração prevista dela (60 min sem fim conhecido, ou o já gravado se passou). Com menos de 5 min, um acompanhante com saldo assume; sem nenhum, a sessão vira `LIMITE` com o motivo em `detail`. O áudio do robô nunca é recusado por cota.

Criar os apps (gratuito):
1. **Google**: Google Cloud Console, novo projeto, ativar "Google Calendar API", tela de consentimento externa, escopo `https://www.googleapis.com/auth/calendar.events.readonly`, credencial "ID do cliente OAuth" (Aplicativo da Web) com redirect `<PUBLIC_API_URL>/api/calendar/google/callback`. O escopo é sensível: em produção exige verificação do app pelo Google (até lá, 100 usuários de teste). Preencha `GOOGLE_OAUTH_CLIENT_ID` e `GOOGLE_OAUTH_CLIENT_SECRET`.
2. **Microsoft**: portal Entra, "Registros de aplicativo", contas de qualquer diretório e pessoais, redirect Web `<PUBLIC_API_URL>/api/calendar/outlook/callback`, permissões delegadas `offline_access Calendars.Read User.Read`, criar um segredo de cliente. Para uso fora do seu tenant, faça a verificação de publicador. Preencha `MS_OAUTH_CLIENT_ID` e `MS_OAUTH_CLIENT_SECRET`.
3. Gere `INTEGRATIONS_ENC_KEY` com `openssl rand -base64 32` (cifra os tokens da agenda, AES-GCM; precisa ser 32 bytes em base64, uma chave em hex desliga agendas e integrações) e `BOT_API_TOKEN` com `openssl rand -hex 32`; o mesmo `BOT_API_TOKEN` vai para o contêiner `bot` (`infra/`). Se a `INTEGRATIONS_ENC_KEY` já existe por causa do Notion, Trello ou Slack, use a mesma.
4. Recrie a API (`dc up -d api`) e confira no log de subida: aparece uma linha por agenda, `disponível` com o endereço de retorno a cadastrar, ou `indisponível` com o motivo.

Webhooks (push) exigem `PUBLIC_API_URL` em https acessível pela internet; em dev local só o polling funciona.

## Coach de fala (V14)
Calculado a partir da transcrição com tempos e falantes, sem LLM (`SpeechCoach`, classe pura). Por falante: palavras por minuto (sobre o tempo falado), vícios de linguagem (né, tipo, então, aí, assim, na verdade, basicamente, enfim, sabe, ééé/hã; regex com fronteira de palavra e filtros de falso positivo, como "um tipo de", "até então", "ele sabe", "assim como"), monólogo mais longo (segmentos seguidos do mesmo falante, pausa até 3 s) e interrupções (turno que começa antes de o anterior acabar ou menos de 0,3 s depois). O resultado fica em `coach_report` (JSONB, só rótulos; nomes e cores entram na leitura) e é recalculado se `SpeechCoach.VERSION` mudar.
- `GET /api/meetings/{id}/coach` (só a dona; `404` de outra pessoa, `409` se a reunião não está `DONE`): `{meetingId, durationSec, speakers: [{label, name, color, talkSeconds, talkPercent, words, wordsPerMinute, fillers: [{term, count}], fillerTotal, fillersPerMinute, longestMonologueSec, interruptionsMade, interruptionsReceived}]}`.
- `GET /api/me/coach/trends`: médias das últimas 10 reuniões `DONE` da pessoa. O falante dela é o que tem nome igual ao da conta (ou ao do e-mail), só o primeiro nome, ou "Eu". `{basis: "voce"|"geral", note, meetingsConsidered, meetingsIdentified, averages: {wordsPerMinute, fillersPerMinute, longestMonologueSec, interruptionsMade, interruptionsReceived}, topFillers, meetings: [{meetingId, title, createdAt, identified, speakerName, ...}]}`. Sem nenhum falante identificado, `basis` é `geral` (média de todos) e `note` explica como identificar.

## Equipes (V14)
Pastas de equipe com papéis `dono` e `membro`. Quem não é membro recebe `404` em tudo; membro lê, mas só o dono da equipe renomeia, apaga, convida e remove os outros (`403`). Cada membro pode sair (`DELETE .../members/{seuId}`), e ao sair leva junto o que compartilhou. O dono não sai (`409`). `id`, `userId`, `inviteId` e `teamId` destas rotas são UUID (o número antigo ainda vale na transição). Id inválido ou desconhecido responde `404` com "Equipe não encontrada.", "Convite não encontrado." ou "Essa pessoa não está na equipe."
- Equipes: `POST /api/teams {name}` (`201`), `GET /api/teams`, `GET|PATCH|DELETE /api/teams/{id}` → `{id, name, role, memberCount, createdAt}`.
- Membros: `GET /api/teams/{id}/members` → `[{userId, name, email, role, joinedAt}]`, `DELETE /api/teams/{id}/members/{userId}` (`204`).
- Convites (por e-mail, guardado em minúsculas; `409` se já é membro ou já há convite pendente): `POST /api/teams/{id}/invites {email}` (`201`), `GET /api/teams/{id}/invites` (pendentes, só dono), `DELETE /api/teams/{id}/invites/{inviteId}` (cancela), `GET /api/me/team-invites` (os endereçados ao e-mail de quem está logado), `POST /api/team-invites/{inviteId}/accept` (devolve a equipe) e `POST /api/team-invites/{inviteId}/decline` (`204`). Convite → `{id, teamId, teamName, email, status: "pendente"|"aceito"|"recusado", invitedByName, createdAt}`. Aceitar/recusar convite de outro e-mail: `404`.
- Compartilhar: `POST /api/meetings/{id}/teams/{teamId}` (só a dona da reunião, que precisa ser da equipe; idempotente) → `{meetingId, teamId, teamName, sharedAt}`; `DELETE` (`204`; a dona, quem compartilhou ou o dono da equipe); `GET /api/meetings/{id}/teams` (equipes com as quais está compartilhada).
- `GET /api/teams/{id}/meetings?q=&status=` → como a listagem de reuniões mais `mine` e `ownerName`.
- `?scope=minhas|equipe:{id}` em `GET /api/meetings` e `GET /api/tasks` (`ScopeController`; sem o parâmetro o comportamento antigo segue). Escopo inválido: `400`. Com `equipe:{id}`, `/api/meetings` devolve a lista de `/api/teams/{id}/meetings`.
- `GET /api/meetings/{id}` traz `mine` (`true` para a dona, `false` para membro de equipe); para membro, `audioAvailable` é sempre `false`.
- Membros leem `GET /api/meetings/{id}` (transcrição, resumo, tarefas) de reuniões compartilhadas com a equipe. Edição, reprocesso, SSE, compartilhar por link, coach e marcar tarefa continuam só da dona (`404` para os outros).
- **Áudio só da dona:** a rota de áudio deve chamar `MeetingAccess.requireAudioAccess(userId, meetingId)` antes de abrir o arquivo (ponto único de checagem; equipe e link público nunca ouvem).
- **Perguntar não muda:** `AskService`/`ChunkRepository` continuam só com `chunk.owner_id` da própria pessoa; reuniões de equipe não entram na busca.

## Fila e worker
O upload grava o áudio (`AudioStorage`, disco local) e cria `meeting` + `job` na mesma transação. O `JobWorker` (`@Scheduled`, um job por vez) pega o próximo com `SELECT ... FOR UPDATE SKIP LOCKED`, roda o `MeetingPipeline` (PREPARE, TRANSCRIBE, DIARIZE, ALIGN, SUMMARIZE, SAVE, FINALIZE) e, no fim, guarda o áudio na reunião (convertido para Opus/Ogg mono 32 kbps; se a conversão falhar, fica o original), marca `DONE` e soma a duração em `app_user.monthly_seconds_used`. Falha: até 3 tentativas com espera crescente, depois `FAILED` (o áudio fica, para reprocessar). O áudio guardado vence pelo plano de quem gravou: 7 dias no Grátis (`AUDIO_RETENTION_DAYS_FREE`) e 365 nos pagos (`AUDIO_RETENTION_DAYS`), gravado em `meeting.audio_expires_at`; `AudioService` apaga os vencidos todo dia, e excluir a reunião, o áudio ou a conta apaga os arquivos. Job com lock de mais de 30 min volta para a fila. `ouvira.worker.enabled=false` desliga o worker.

## Pipeline de áudio real (etapa 5)
- **PREPARE**: ffprobe mede a duração (acima de 2 h falha sem nova tentativa) e o ffmpeg gera um WAV 16 kHz mono numa pasta temporária, apagada no fim (também em caso de erro).
- **TRANSCRIBE** (`GroqSpeechToText`): divide o áudio em MP3 16 kHz mono de 10 min com 2 s de sobreposição (bem abaixo dos 25 MB da Groq), envia cada pedaço (`verbose_json`, `language=pt`), soma o offset e remove a sobreposição. Em 429 espera o `retry-after` (até 3 tentativas, no máximo 60 s); passando disso lança `RateLimitedException` e o `JobWorker` reagenda o job (`run_after`) sem gastar tentativa.
- **DIARIZE** (`SherpaDiarizer`): pyannote 3.0 + CAM++, número de falantes automático (limiar 0,5), sobre o WAV.
- **ALIGN** (`Aligner`): cada trecho recebe o falante com maior sobreposição.

Para ativar cada provider real (sem eles valem os falsos de `FakeProvidersConfig`):
1. ffmpeg: instale `ffmpeg` e defina `OUVIRA_AUDIO_FFMPEG_ENABLED=true`.
2. Groq: defina `GROQ_API_KEY`.
3. Sherpa: os jars do sherpa-onnx não estão no Maven Central, então o `SherpaDiarizer` os carrega por reflexão de uma pasta (o `./mvnw test` não precisa deles). Baixe os jars (`sherpa-onnx-jvm-2.0.3.jar` e o `sherpa-onnx-native-lib-<so>-2.0.3.jar`) e os modelos (`sherpa-onnx-pyannote-segmentation-3-0/model.onnx` e `3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx`) com `spikes/diarizacao/baixar-modelos.sh`, aponte `OUVIRA_DIARIZATION_LIBS_DIR` e `OUVIRA_DIARIZATION_MODELS_DIR` para as pastas e defina `OUVIRA_DIARIZATION_ENABLED=true`. O `Dockerfile` faz tudo isso (ffmpeg via apt, jars e modelos linux-aarch64 num estágio de build, imagem Ubuntu/glibc).

Testes de integração no Postgres (`*IT`, rodam no `verify` pelo failsafe): só com `OUVIRA_IT=true` e um Postgres com pgvector em `DB_URL`/`DB_USER`/`DB_PASSWORD`; sem isso são pulados. O CI (`.github/workflows/ci.yml`) roda todos contra `pgvector/pgvector:0.8.0-pg16`. Cobrem: migrations do zero + `ddl-auto=validate`, fila com `FOR UPDATE SKIP LOCKED` sob concorrência e o fluxo upload → job → pipeline (fornecedores falsos) → DONE. Usam `TRUNCATE`, então não aponte para um banco com dados.

Teste de integração do sherpa (opcional): `SHERPA_LIBS_DIR`, `SHERPA_MODELS_DIR` e `SHERPA_TEST_WAV` definidos rodam `SherpaDiarizerIntegrationTest`.

## Resumo (LLM)
A etapa SUMMARIZE chama o `SummaryService`: transcrição de até ~3k tokens (caracteres/4) vai numa chamada só; acima disso, blocos de ~2,5k tokens (para caber nos 8K TPM do `openai/gpt-oss-120b` grátis) (map) e uma junção final (reduce), com até 8 decisões e tarefas sem duplicatas. Os prompts em PT-BR ficam em `src/main/resources/prompts/` (um `tipo-*.txt` por tipo de reunião). O `GroqLlmClient` usa `response_format: json_object`, valida com Bean Validation, tenta de novo uma vez se o JSON vier inválido e respeita o `retry-after` em 429 (3 tentativas, depois `LlmRateLimitException`).

Variáveis: `GROQ_API_KEY` (`ouvira.groq.api-key`) e `GROQ_LLM_MODEL` (`ouvira.groq.llm-model`, padrão `openai/gpt-oss-120b`: o `llama-3.3-70b-versatile` não está no plano gratuito da Groq).

## Cota da Groq (etapa 7)
A cota é da conta. A tabela `groq_usage` (V6) é o livro de uso por hora e por dia (UTC), alimentado pelos providers via `GroqQuotaService` com o uso da resposta e os headers `x-ratelimit-*`. Antes de pegar um job, o worker estima o custo (segundos de áudio + tokens do resumo); se não couber, o job fica `QUEUED` com `run_after` no início da próxima janela, sem gastar tentativa. `queuePosition` e `etaText` ("em alguns minutos", "hoje à noite", "amanhã cedo"...) vêm do upload, do `GET /api/meetings/{id}` e do SSE. O uso mensal (`monthly_seconds_used`) zera sozinho quando `usage_month` fica para trás (upload, `/api/me` e worker). Ao concluir, o `MeetingNotifier` envia o e-mail "reunião pronta" se `notify_email` estiver ligado (`PATCH /api/me` com `notifyEmail`).

## Relatório e e-mails (V12)
- **Relatório**: o prompt (`prompts/formato.txt`, `reduce.txt`) pede, junto do resumo, `topics` (3 a 8, com `startSec`/`endSec` tirados dos `[mm:ss]` da transcrição) e `openQuestions` (até 8). `SummaryService.clean` descarta tópicos sem título, corrige fim antes do início, ordena e limita a 12; perguntas sem duplicatas. Ficam em `summary.topics_json` e `summary.open_questions_json`. Se o modelo omitir os campos, viram listas vazias.
- **Recapitulação**: ao fim do pipeline o `MeetingNotifier` manda `recapitulacao.html`/`.txt` (resumo, decisões, tarefas, perguntas em aberto e link) se `recapEmail` estiver ligado; com ele desligado, cai no aviso simples de "reunião pronta" se `notifyEmail` estiver ligado. Nunca os dois. Falha no envio só vira log.
- **Resumo da semana**: `WeeklyDigestService`, `@Scheduled` às sextas 17h no `OUVIRA_TIMEZONE`. Quem tem reunião `DONE` nos últimos 7 dias e `weeklyEmail` ligado recebe `resumo-semana.html`/`.txt` (reuniões, decisões e tarefas em aberto dessas reuniões) com link de descadastro; `app_user.weekly_sent_at` evita envio duplicado na mesma semana. `OUVIRA_WEEKLY_ENABLED=false` desliga.
- Os modelos aceitam `{{{nome}}}` (três chaves) para blocos de HTML montados no `EmailComposer`; ver `templates/email/LEIA-ME.md`.
