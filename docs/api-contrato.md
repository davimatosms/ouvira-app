# Contrato da API (v0.1)

Rascunho combinado entre o app web (`web/`), a extensão (`extension/`) e a API (`api/`). Enquanto o backend das etapas 3 a 8 não existe, o front e a extensão usam uma **camada simulada** (modo demo) com as mesmas formas. Base: `NEXT_PUBLIC_API_URL` (web) ou a configuração da extensão. Respostas em JSON e erros no formato `{ "message": "texto em PT-BR" }`.

## Autenticação (sem senha)
O header `Authorization: Bearer <jwt>` vale para todas as rotas, exceto as de login.

| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| POST | `/api/auth/google` | `{ idToken }` (Google Identity Services) | `200 { token, user }` |
| POST | `/api/auth/email/start` | `{ email, turnstileToken }` | `204`: envia um código de 6 dígitos, válido por 10 min. Pode reenviar após 60 s |
| POST | `/api/auth/email/verify` | `{ email, code }` | `200 { token, user }`, `400` se o código for inválido ou expirado. Bloqueia após 5 tentativas |
| GET | `/api/me` | — | `{ id, name, email, avatarUrl, usage: { minutesUsed, minutesLimit } }` |
| POST | `/api/auth/logout` | — | `204` |

`user` = `{ id, name, email, avatarUrl }`. Quem entra pela primeira vez por e-mail tem `name` nulo; o onboarding pede o nome.

## Reuniões
| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| GET | `/api/meetings?q=&status=` | — | `[{ id, title, type, durationSec, createdAt, status, speakers }]` |
| POST | `/api/meetings` | multipart: `file`, `title`, `type`, `source` (`upload` ou `extension`) | `201 { id, status: "QUEUED", queuePosition, etaText }` |
| GET | `/api/meetings/{id}` | — | `{ id, title, type, status, durationSec, createdAt, speakers: [{ label, name, color }], segments: [{ speaker, startSec, endSec, text }], summary, decisions: [string], tasks: [Task] }` |
| PATCH | `/api/meetings/{id}` | `{ title?, summary?, speakers? }` | reunião atualizada |
| DELETE | `/api/meetings/{id}` | — | `204` |
| GET | `/api/meetings/{id}/events` | SSE | `{ status, step, progress }` |

`status`: `QUEUED`, `PROCESSING`, `DONE` ou `FAILED`. `type`: `geral`, `daily`, `1:1`, `entrevista`, `aula` ou `cliente`.

## Tarefas e Perguntar
| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| GET | `/api/tasks?done=` | — | `[Task]` |
| PATCH | `/api/tasks/{id}` | `{ done }` | `Task` |
| POST | `/api/ask` | `{ question }` | `{ answer, citations: [{ meetingId, meetingTitle, startSec, quote }] }` |

`Task` = `{ id, meetingId, meetingTitle, text, owner, due, done, startSec }`.
