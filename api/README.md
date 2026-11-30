# Ouvira API

Spring Boot 3.5 (Java 21), em camadas MVC: `controller` (HTTP), `service` (regras), `repository` (Spring Data JPA), `model` (entidades), `dto`, `config`, `exception` (erros em PT-BR) e `provider` (interfaces `SpeechToText`, `Diarizer`, `LlmClient`). A "view" é o `web/`; a API só responde JSON.

## Rodar
```bash
docker compose -f infra/docker-compose.yml up db      # Postgres 16 + pgvector
cd api && ./mvnw spring-boot:run                      # perfil local (padrão)
./mvnw verify                                         # testes (não precisam de banco)
```
As migrações Flyway (`src/main/resources/db/migration`) rodam na subida. Stack completa: `docker compose -f infra/docker-compose.yml --env-file infra/.env up --build`.

## Variáveis
| Variável | Local (padrão) | Obs. |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/ouvira` | obrigatória no perfil `prod` |
| `DB_USER` / `DB_PASSWORD` | `ouvira` / `ouvira_dev` | obrigatórias no `prod` |
| `CORS_ORIGINS` | `http://localhost:3000` | origens separadas por vírgula |
| `PUBLIC_API_URL` | `http://localhost:8080` | base do link de confirmação |
| `JWT_SECRET` | valor de dev marcado (só no perfil `local`) | HS256, mínimo 32 caracteres; obrigatória no `prod` |
| `CODE_PEPPER` | vazio (usa `JWT_SECRET`) | pepper do HMAC dos códigos de login |
| `GOOGLE_CLIENT_ID` | vazio | client id OAuth Web do Google; vazio desativa o login Google |
| `TURNSTILE_SECRET` | vazio | vazio aceita qualquer captcha (dev) |
| `SMTP_HOST` / `SMTP_PORT` / `SMTP_USER` / `SMTP_PASSWORD` | vazio / `587` | com host: envio real (Oracle Email Delivery); sem host: o código aparece no log |
| `MAIL_FROM` | `Ouvira <nao-responda@ouvira.app>` | remetente (precisa ser um sender aprovado) |
| `AUDIO_DIR` | `./data/audio` | pasta do áudio enquanto a reunião espera o processamento (apagado no fim) |
| `MONTHLY_MINUTES` | `600` | limite mensal de áudio por usuário (upload e `usage.minutesLimit` de `/api/me`) |
| `OUVIRA_AUDIO_FFMPEG_ENABLED` | `false` | `true` usa ffmpeg/ffprobe (`FFMPEG_PATH`, `FFPROBE_PATH`); `false` usa conversor falso |
| `GROQ_API_KEY` | vazio | com chave: transcrição real (Whisper na Groq); vazio: `SpeechToText` falso |
| `GROQ_STT_MODEL` | `whisper-large-v3` | modelo de transcrição |
| `OUVIRA_DIARIZATION_ENABLED` | `false` | `true` ativa o sherpa-onnx, se os modelos existirem |
| `OUVIRA_DIARIZATION_MODELS_DIR` / `OUVIRA_DIARIZATION_LIBS_DIR` | `/opt/sherpa/models` / `/opt/sherpa/libs` | modelos e jars do sherpa-onnx |
| `SPRING_PROFILES_ACTIVE` | `local` | `prod` em produção |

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
- `GET /actuator/health`.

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

Teste de integração do sherpa (opcional): `SHERPA_LIBS_DIR`, `SHERPA_MODELS_DIR` e `SHERPA_TEST_WAV` definidos rodam `SherpaDiarizerIntegrationTest`.

## Resumo (LLM)
A etapa SUMMARIZE chama o `SummaryService`: transcrição de até ~6k tokens (caracteres/4) vai numa chamada só; acima disso, blocos de ~5k tokens (map) e uma junção final (reduce), com até 8 decisões e tarefas sem duplicatas. Os prompts em PT-BR ficam em `src/main/resources/prompts/` (um `tipo-*.txt` por tipo de reunião). O `GroqLlmClient` usa `response_format: json_object`, valida com Bean Validation, tenta de novo uma vez se o JSON vier inválido e respeita o `retry-after` em 429 (3 tentativas, depois `LlmRateLimitException`).

Variáveis: `GROQ_API_KEY` (`ouvira.groq.api-key`) e `GROQ_LLM_MODEL` (`ouvira.groq.llm-model`, padrão `llama-3.3-70b-versatile`).
