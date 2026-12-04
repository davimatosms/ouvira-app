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
| `PUBLIC_API_URL` | `http://localhost:8080` | base do link de confirmação |
| `JWT_SECRET` | sem padrão | HS256, mínimo 32 caracteres; obrigatória (gere com `openssl rand -hex 32`) |
| `CODE_PEPPER` | vazio (usa `JWT_SECRET`) | pepper do HMAC dos códigos de login |
| `GOOGLE_CLIENT_ID` | vazio | client id OAuth Web do Google; vazio desativa o login Google |
| `TURNSTILE_SECRET` | vazio | vazio aceita qualquer captcha (dev) |
| `SMTP_HOST` / `SMTP_PORT` / `SMTP_USER` / `SMTP_PASSWORD` | vazio / `587` | com host: envio real (Oracle Email Delivery); sem host: o código aparece no log |
| `MAIL_FROM` | `Ouvira <nao-responda@ouvira.app>` | remetente (precisa ser um sender aprovado) |
| `AUDIO_DIR` | `./data/audio` | pasta do áudio enquanto a reunião espera o processamento (apagado no fim) |
| `MONTHLY_MINUTES` | `600` | limite mensal de áudio por usuário (upload e `usage.minutesLimit` de `/api/me`) |
| `DAILY_MINUTES_PER_USER` | `120` | teto diário de áudio por usuário (403 ao passar), para ninguém consumir a cota de todos |
| `APP_URL` | `http://localhost:3000` | base do link do e-mail "reunião pronta" (`/app/reuniao?id=`) |
| `OUVIRA_TIMEZONE` | `America/Sao_Paulo` | fuso do "dia" do usuário, do reset mensal e dos textos da previsão |
| `GROQ_STT_AUDIO_PER_HOUR` / `GROQ_STT_AUDIO_PER_DAY` | `7200` / `28800` | cota de áudio do Whisper (segundos) |
| `GROQ_LLM_TPD` (e `_TPM`, `_RPM`, `_RPD`) | `200000` (`8000`, `30`, `1000`) | cota do LLM; todos os limites ficam em `ouvira.groq.limits.*` |
| `OUVIRA_AUDIO_FFMPEG_ENABLED` | `false` | `true` usa ffmpeg/ffprobe (`FFMPEG_PATH`, `FFPROBE_PATH`); `false` usa conversor falso |
| `GROQ_API_KEY` | vazio | com chave: transcrição real (Whisper na Groq); vazio: `SpeechToText` falso |
| `GROQ_STT_MODEL` | `whisper-large-v3` | modelo de transcrição |
| `OUVIRA_DIARIZATION_ENABLED` | `false` | `true` ativa o sherpa-onnx, se os modelos existirem |
| `OUVIRA_DIARIZATION_MODELS_DIR` / `OUVIRA_DIARIZATION_LIBS_DIR` | `/opt/sherpa/models` / `/opt/sherpa/libs` | modelos e jars do sherpa-onnx |
| `SPRING_PROFILES_ACTIVE` | `local` | `prod` em produção (logs em JSON, uma linha por evento, com `requestId`/`jobId`/`meetingId`) |
| `BETA_INVITE_ONLY` | `false` | `true` = só cria conta quem tem convite (beta fechado); quem já tem conta continua entrando |
| `BETA_INVITE_DAYS` | `14` | validade do convite em dias |
| `ADMIN_EMAIL` | vazio | recebe os alertas (job que falhou de vez, cota diária da Groq); vazio = só log |
| `ADMIN_EMAILS` | vazio (= `ADMIN_EMAIL`) | e-mails com acesso a `/api/admin/**`, separados por vírgula |
| `ALERT_DEDUP_WINDOW` | `PT6H` | o mesmo alerta sai no máximo uma vez nessa janela (memória; reiniciar zera) |
| `ALERT_GROQ_DAILY_THRESHOLD` | `0.8` | fração da cota diária da Groq que dispara o alerta |

## Endpoints
- `POST /api/waitlist` `{ "email": "...", "source": "opcional" }`: `201 {"status":"ok"}`; `200` se já existe; `400` e-mail inválido; `429` acima de 5 por minuto por IP.
- `GET /api/waitlist/confirm?token=...`: marca `confirmed_at` (`404` se o token não existe).
- Login (ver `docs/api-contrato.md`): `POST /api/auth/google`, `POST /api/auth/email/start`, `POST /api/auth/email/verify`, `POST /api/auth/logout`; conta: `GET|PATCH|DELETE /api/me`. Demais rotas exigem `Authorization: Bearer <jwt>` (HS256, 30 dias; principal `AuthUser(id, email)`).
- Códigos por e-mail: 6 dígitos, validade de 10 min, 5 tentativas, uso único, reenvio após 60 s e no máximo 5 por hora por e-mail (429). Só o HMAC é guardado.
- CORS: `CORS_ORIGINS` aceita várias origens; a extensão do Chrome precisa entrar como `chrome-extension://<id>`.

Sem `SMTP_HOST`, os e-mails (confirmação e código de login) são só escritos no log.
- Reuniões (exigem login; reunião de outra pessoa responde `404`):
  - `POST /api/meetings` (multipart `file`, `title`, `type`, `source`): `201 {id, status, queuePosition, etaText}`. Aceita mp3, m4a, wav, webm, ogg e mp4 até 500 MB; `403` se passar do limite mensal.
  - `GET /api/meetings?q=&status=`, `GET|PATCH|DELETE /api/meetings/{id}`.
  - `POST /api/meetings/{id}/reprocess`: `202`, só se `FAILED` e o áudio ainda existir.
  - `GET /api/meetings/{id}/events`: SSE `{status, step, progress}` (consulta a cada 2 s, fecha em `DONE` ou `FAILED`).
- Tarefas: `POST /api/meetings/{id}/tasks`, `GET /api/tasks?done=`, `PATCH /api/tasks/{id}`.
- Perguntar (RAG, exige login): `POST /api/ask` `{ "question": "..." }` (até 500 caracteres) responde `200 {answer, citations: [{meetingId, meetingTitle, startSec, quote}]}`. Só busca nas reuniões de quem pergunta (`chunk.owner_id`). Busca híbrida (pgvector + `tsvector` 'portuguese', Reciprocal Rank Fusion), resposta da Groq via `LlmClient`; as citações vêm dos trechos encontrados, nunca do modelo. Sem trechos, responde "Não encontrei nada..." sem gastar cota. `400` pergunta vazia ou grande, `429` mais de 6 por minuto por usuário (`ASK_RATE_LIMIT_PER_MINUTE`) ou limite da Groq, `503` quando as perguntas já usaram 80% dos tokens diários (`ASK_MAX_DAY_FRACTION`; o resto é do resumo), `502` falha do LLM.
  - Indexação: ao fim do pipeline (`ChunkIndexer`), os trechos da transcrição viram `chunk` (~600 caracteres) com embedding de 384 dimensões; falhar ao indexar não derruba a reunião. Reuniões antigas não são indexadas sozinhas.
  - Embeddings: `Embedder`. Com `OUVIRA_EMBEDDING_ENABLED=true` e `model.onnx` + `tokenizer.json` (paraphrase-multilingual-MiniLM-L12-v2 exportado para ONNX) em `OUVIRA_EMBEDDING_MODELS_DIR` (`/opt/embeddings`), usa ONNX Runtime na JVM (`OnnxEmbedder`). Sem isso vale o `FakeEmbedder` (palavras em comum, só para dev e testes).
- `GET /actuator/health`.

## Coach de fala (V14)
Calculado a partir da transcrição com tempos e falantes, sem LLM (`SpeechCoach`, classe pura). Por falante: palavras por minuto (sobre o tempo falado), vícios de linguagem (né, tipo, então, aí, assim, na verdade, basicamente, enfim, sabe, ééé/hã; regex com fronteira de palavra e filtros de falso positivo, como "um tipo de", "até então", "ele sabe", "assim como"), monólogo mais longo (segmentos seguidos do mesmo falante, pausa até 3 s) e interrupções (turno que começa antes de o anterior acabar ou menos de 0,3 s depois). O resultado fica em `coach_report` (JSONB, só rótulos; nomes e cores entram na leitura) e é recalculado se `SpeechCoach.VERSION` mudar.
- `GET /api/meetings/{id}/coach` (só a dona; `404` de outra pessoa, `409` se a reunião não está `DONE`): `{meetingId, durationSec, speakers: [{label, name, color, talkSeconds, talkPercent, words, wordsPerMinute, fillers: [{term, count}], fillerTotal, fillersPerMinute, longestMonologueSec, interruptionsMade, interruptionsReceived}]}`.
- `GET /api/me/coach/trends`: médias das últimas 10 reuniões `DONE` da pessoa. O falante dela é o que tem nome igual ao da conta (ou ao do e-mail), só o primeiro nome, ou "Eu". `{basis: "voce"|"geral", note, meetingsConsidered, meetingsIdentified, averages: {wordsPerMinute, fillersPerMinute, longestMonologueSec, interruptionsMade, interruptionsReceived}, topFillers, meetings: [{meetingId, title, createdAt, identified, speakerName, ...}]}`. Sem nenhum falante identificado, `basis` é `geral` (média de todos) e `note` explica como identificar.

## Equipes (V14)
Pastas de equipe com papéis `dono` e `membro`. Quem não é membro recebe `404` em tudo; membro lê, mas só o dono da equipe renomeia, apaga, convida e remove os outros (`403`). Cada membro pode sair (`DELETE .../members/{seuId}`), e ao sair leva junto o que compartilhou. O dono não sai (`409`).
- Equipes: `POST /api/teams {name}` (`201`), `GET /api/teams`, `GET|PATCH|DELETE /api/teams/{id}` → `{id, name, role, memberCount, createdAt}`.
- Membros: `GET /api/teams/{id}/members` → `[{userId, name, email, role, joinedAt}]`, `DELETE /api/teams/{id}/members/{userId}` (`204`).
- Convites (por e-mail, guardado em minúsculas; `409` se já é membro ou já há convite pendente): `POST /api/teams/{id}/invites {email}` (`201`), `GET /api/teams/{id}/invites` (pendentes, só dono), `DELETE /api/teams/{id}/invites/{inviteId}` (cancela), `GET /api/me/team-invites` (os endereçados ao e-mail de quem está logado), `POST /api/team-invites/{inviteId}/accept` (devolve a equipe) e `POST /api/team-invites/{inviteId}/decline` (`204`). Convite → `{id, teamId, teamName, email, status: "pendente"|"aceito"|"recusado", invitedByName, createdAt}`. Aceitar/recusar convite de outro e-mail: `404`.
- Compartilhar: `POST /api/meetings/{id}/teams/{teamId}` (só a dona da reunião, que precisa ser da equipe; idempotente) → `{meetingId, teamId, teamName, sharedAt}`; `DELETE` (`204`; a dona, quem compartilhou ou o dono da equipe); `GET /api/meetings/{id}/teams` (equipes com as quais está compartilhada).
- `GET /api/teams/{id}/meetings?q=&status=` → como a listagem de reuniões mais `mine` e `ownerName`.
- `?scope=minhas|equipe:{id}` em `GET /api/meetings` e `GET /api/tasks` (`ScopeController`; sem o parâmetro o comportamento antigo segue). Escopo inválido: `400`. Com `equipe:{id}`, `/api/meetings` devolve a lista de `/api/teams/{id}/meetings`.
- Membros leem `GET /api/meetings/{id}` (transcrição, resumo, tarefas) de reuniões compartilhadas com a equipe. Edição, reprocesso, SSE, compartilhar por link, coach e marcar tarefa continuam só da dona (`404` para os outros).
- **Áudio só da dona:** a rota de áudio deve chamar `MeetingAccess.requireAudioAccess(userId, meetingId)` antes de abrir o arquivo (ponto único de checagem; equipe e link público nunca ouvem).
- **Perguntar não muda:** `AskService`/`ChunkRepository` continuam só com `chunk.owner_id` da própria pessoa; reuniões de equipe não entram na busca.

## Fila e worker
O upload grava o áudio (`AudioStorage`, disco local) e cria `meeting` + `job` na mesma transação. O `JobWorker` (`@Scheduled`, um job por vez) pega o próximo com `SELECT ... FOR UPDATE SKIP LOCKED`, roda o `MeetingPipeline` (PREPARE, TRANSCRIBE, DIARIZE, ALIGN, SUMMARIZE, SAVE, FINALIZE) e, no fim, apaga o áudio, marca `DONE` e soma a duração em `app_user.monthly_seconds_used`. Falha: até 3 tentativas com espera crescente, depois `FAILED` (o áudio fica, para reprocessar). Job com lock de mais de 30 min volta para a fila. `ouvira.worker.enabled=false` desliga o worker.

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
