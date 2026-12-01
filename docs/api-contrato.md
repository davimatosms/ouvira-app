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
| GET | `/api/meetings/{id}` | — | `{ id, title, type, status, durationSec, createdAt, speakers: [{ label, name, color }] (`color` é hex, ex. `#C2410C`), segments: [{ speaker, startSec, endSec, text }], summary, decisions: [string], tasks: [Task], queuePosition, etaText, errorCode }` (`queuePosition`/`etaText` só na fila ou processando; senão `null`. `errorCode` só quando `status` é `FAILED`; senão `null`. Ver [Códigos de falha](#códigos-de-falha-errorcode)) |
| PATCH | `/api/meetings/{id}` | `{ title?, summary?, speakers? }` | reunião atualizada |
| DELETE | `/api/meetings/{id}` | — | `204` |
| GET | `/api/meetings/{id}/events` | SSE | evento `status` com `{ status, step, progress, queuePosition, etaText, errorCode }` (`errorCode` só em `FAILED`, senão `null`): `step` é texto (`PREPARE`, `TRANSCRIBE`, `DIARIZE`, `ALIGN`, `SUMMARIZE`, `SAVE`, `FINALIZE`, `DONE`) e `progress` vai de 0 a 100. O servidor consulta a cada 2 s e fecha em `DONE`/`FAILED`. O front lê com `fetch` (EventSource não envia `Authorization`) |
| POST | `/api/meetings/{id}/reprocess` | — | `202 { id, status: "QUEUED", queuePosition, etaText }`. `409` se a reunião não falhou ou o áudio já foi apagado |
| POST | `/api/meetings/{id}/tasks` | `{ text, owner?, due? }` (`due` = `yyyy-mm-dd`) | `201 Task` |
| GET | `/api/meetings/{id}/share` (**ainda não existe na API**) | — | `{ url, includeTranscript, expiresAt }` ou `404` |
| POST | `/api/meetings/{id}/share` | `{ includeTranscript, expiresInDays }` | `201 { url, includeTranscript, expiresAt }` |
| DELETE | `/api/meetings/{id}/share` | — | `204`: revoga o link |

`status`: `QUEUED`, `PROCESSING`, `DONE` ou `FAILED`. `type`: `geral`, `daily`, `1:1`, `entrevista`, `aula` ou `cliente`.

Id no path que não é número (ex.: `/api/meetings/abc`): `400 { status: "erro", message }`. Id numérico que não existe ou não é do usuário: `404`. Vale para todas as rotas com `{id}`, inclusive `/api/tasks/{id}`.

### Códigos de falha (`errorCode`)
Gravado quando o processamento falha de vez (`status: FAILED`) e apagado quando a reunião volta para a fila (reprocessar). Lista estável: o front escolhe a mensagem pelo código e não deve depender do texto. Código desconhecido = tratar como `INTERNAL`.

| `errorCode` | Quando acontece | O que mostrar / ação | Reprocessar ajuda? |
|---|---|---|---|
| `AUDIO_NOT_FOUND` | O arquivo de áudio não estava mais no servidor quando o job rodou | "Não encontramos o áudio desta reunião. Envie o arquivo de novo." | Não (reenviar) |
| `AUDIO_INVALID` | Não foi possível ler a duração do áudio (arquivo corrompido ou vazio) | "Não conseguimos ler este arquivo. Confira se ele toca e envie de novo." | Não (reenviar outro arquivo) |
| `AUDIO_TOO_LONG` | O áudio passa de 2 horas, o limite por arquivo | "A reunião passa de 2 horas. Corte o arquivo e envie em partes." | Não |
| `TRANSCRIPTION_FAILED` | A transcrição (Groq) falhou nas 3 tentativas | "A transcrição falhou. Tente reprocessar." | Sim |
| `DIARIZATION_FAILED` | A separação por falante falhou nas 3 tentativas | "A separação por falante falhou. Tente reprocessar." | Sim |
| `SUMMARY_FAILED` | O resumo/decisões/tarefas (Groq) falharam nas 3 tentativas | "O resumo falhou. Tente reprocessar." | Sim |
| `QUOTA_EXCEEDED` | O limite gratuito da Groq (da conta, compartilhado) ficou esgotado nas 3 tentativas | "Estamos no limite de uso da IA agora. Tente reprocessar mais tarde." | Sim, mais tarde |
| `INTERNAL` | Qualquer outra falha (inclui processamento travado) | "Algo deu errado ao processar. Tente reprocessar." | Sim |

Falta de cota da Groq na transcrição normalmente **não** vira falha: o job volta para a fila (`QUEUED`) e espera a próxima janela.

## Tarefas e Perguntar
| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| GET | `/api/tasks?done=` | — | `[Task]` |
| PATCH | `/api/tasks/{id}` | `{ done }` | `Task` |
| POST | `/api/ask` (**ainda não existe na API**) | `{ question }` | `{ answer, citations: [{ meetingId, meetingTitle, startSec, quote }] }` |

`Task` = `{ id, meetingId, meetingTitle, text, owner, due, done, startSec }`.

`Task` na API: `startSec` pode ser nulo (o front usa 0). `/share` e `/ask` só funcionam no modo demo até o backend implementar.
