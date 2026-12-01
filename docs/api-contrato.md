# Contrato da API (v0.1)

Alinhado ao código real da API (`api/.../controller` e `dto`), que é a fonte da verdade. Entre o app web (`web/`), a extensão (`extension/`) e a API (`api/`). Sem `NEXT_PUBLIC_API_URL` o front usa uma **camada simulada** (modo demo). **Ids são numéricos (`Long`) na API; o front converte para string.** Erros: `{ "status": "erro", "message": "texto em PT-BR" }`. Base: `NEXT_PUBLIC_API_URL` (web) ou a configuração da extensão. Respostas em JSON e erros no formato `{ "message": "texto em PT-BR" }`.

## Autenticação (sem senha)
O header `Authorization: Bearer <jwt>` vale para todas as rotas, exceto as de login.

| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| POST | `/api/auth/google` | `{ idToken }` (o `credential` do Google Identity Services) | `200 { token, user }` |
| POST | `/api/auth/email/start` | `{ email, turnstileToken }` (token pode ir vazio em dev) | `204`: envia um código de 6 dígitos, válido por 10 min. Pode reenviar após 60 s |
| POST | `/api/auth/email/verify` | `{ email, code }` | `200 { token, user }`, `400` se o código for inválido ou expirado. Bloqueia após 5 tentativas |
| GET | `/api/me` | — | `{ id, name, email, avatarUrl, usage: { minutesUsed, minutesLimit }, notifyEmail }` |
| PATCH | `/api/me` | `{ name?, notifyEmail? }` | `/api/me` atualizado |
| DELETE | `/api/me` | — | `204`: exclui a conta e todos os dados (LGPD) |
| POST | `/api/auth/logout` | — | `204` |

`user` = `{ id, name, email, avatarUrl }`. Quem entra pela primeira vez por e-mail tem `name` nulo; o onboarding pede o nome.

## Reuniões
| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| GET | `/api/meetings?q=&status=` | — | `[{ id, title, type, durationSec, createdAt, status, speakers: [{ label, name, color }] }]` (`speakers` é a lista, não a contagem; sem `snippet`, `step` ou `progress`) |
| POST | `/api/meetings` | multipart: `file`, `title`, `type`, `source` (`upload` ou `extension`) | `201 { id, status: "QUEUED", queuePosition, etaText }`. Formatos: `mp3`, `m4a`, `wav`, `webm`, `ogg`, `mp4`, com MIME de áudio (MIME vazio é recusado; o front corrige pelo nome do arquivo). Erros: `403` cota do mês ou teto diário (a mensagem diz qual), `413` arquivo acima de 500 MB, `400` formato/tipo inválido |
| GET | `/api/meetings/{id}` | — | `{ id, title, type, status, durationSec, createdAt, speakers: [{ label, name, color }] (`color` é hex, ex. `#C2410C`), segments: [{ speaker, startSec, endSec, text }], summary, decisions: [string], tasks: [Task], queuePosition, etaText }` (`queuePosition`/`etaText` só na fila ou processando; senão `null`) |
| PATCH | `/api/meetings/{id}` | `{ title?, summary?, speakers? }` | reunião atualizada |
| DELETE | `/api/meetings/{id}` | — | `204` |
| GET | `/api/meetings/{id}/events` | SSE | evento `status` com `{ status, step, progress, queuePosition, etaText }`: `step` é texto (`PREPARE`, `TRANSCRIBE`, `DIARIZE`, `ALIGN`, `SUMMARIZE`, `SAVE`, `FINALIZE`, `DONE`) e `progress` vai de 0 a 100. O servidor consulta a cada 2 s e fecha em `DONE`/`FAILED`. O front lê com `fetch` (EventSource não envia `Authorization`) |
| POST | `/api/meetings/{id}/reprocess` | — | `202 { id, status: "QUEUED", queuePosition, etaText }`. `409` se a reunião não falhou ou o áudio já foi apagado |
| POST | `/api/meetings/{id}/tasks` | `{ text, owner?, due? }` (`due` = `yyyy-mm-dd`) | `201 Task` |
| GET | `/api/meetings/{id}/share` (**ainda não existe na API**) | — | `{ url, includeTranscript, expiresAt }` ou `404` |
| POST | `/api/meetings/{id}/share` | `{ includeTranscript, expiresInDays }` | `201 { url, includeTranscript, expiresAt }` |
| DELETE | `/api/meetings/{id}/share` | — | `204`: revoga o link |

`status`: `QUEUED`, `PROCESSING`, `DONE` ou `FAILED`. `type`: `geral`, `daily`, `1:1`, `entrevista`, `aula` ou `cliente`.

## Tarefas e Perguntar
| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| GET | `/api/tasks?done=` | — | `[Task]` |
| PATCH | `/api/tasks/{id}` | `{ done }` | `Task` |
| POST | `/api/ask` (**ainda não existe na API**) | `{ question }` | `{ answer, citations: [{ meetingId, meetingTitle, startSec, quote }] }` |

`Task` = `{ id, meetingId, meetingTitle, text, owner, due, done, startSec }`.

`Task` na API: `startSec` pode ser nulo (o front usa 0). `/share` e `/ask` só funcionam no modo demo até o backend implementar.
