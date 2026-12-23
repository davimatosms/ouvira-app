# Contrato da API (v0.1 + v0.2)

Alinhado ao código real da API (`api/.../controller` e `dto`), que é a fonte da verdade. Entre o app web (`web/`), a extensão (`extension/`) e a API (`api/`). Sem `NEXT_PUBLIC_API_URL` o front usa uma **camada simulada** (modo demo). **Reunião, equipe, convite, membro de equipe, tarefa, histórico do Perguntar, sessão do robô, webhook, entrega, token do MCP e evento da agenda usam UUID, e só o UUID completo vale nas rotas: número dá `404` como um id desconhecido (#161).** Erros: `{ "status": "erro", "message": "texto em PT-BR", "code"? }`; `code` só aparece nos erros que têm código estável (link público compartilhado e convites do beta fechado) e o front escolhe a mensagem por ele. Base: `NEXT_PUBLIC_API_URL` (web) ou a configuração da extensão. Respostas em JSON e erros no formato `{ "message": "texto em PT-BR" }`.

## Autenticação (sem senha)
O header `Authorization: Bearer <jwt>` vale para todas as rotas, exceto as de login e as de `/api/public/**`.

| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| POST | `/api/auth/google` | `{ idToken, inviteCode? }` (o `credential` do Google Identity Services) | `200 { token, user }`. `403` com `code` de convite no beta fechado (ver [Beta fechado](#beta-fechado-convites)) |
| POST | `/api/auth/email/start` | `{ email, turnstileToken, inviteCode? }` (token pode ir vazio em dev) | `204`: envia um código de 6 dígitos, válido por 10 min. Pode reenviar após 60 s. No beta fechado, `403` com `code` de convite **antes** de mandar o e-mail |
| POST | `/api/auth/email/verify` | `{ email, code, inviteCode? }` | `200 { token, user }`, `400` se o código for inválido ou expirado. Bloqueia após 5 tentativas. No beta fechado, `403` com `code` de convite |
| GET | `/api/me` | — | `{ id, name, email, avatarUrl, usage: { minutesUsed, minutesLimit }, notifyEmail, feedbackPrompt }` (`feedbackPrompt`: a pergunta de feedback ainda não abriu sozinha para a pessoa) |
| GET | `/api/plans` | — (público) | `[{ code, name, priceMonthlyCents, priceAnnualCents, minSeats, monthlyMinutes, audioRetentionDays, audioReplay, entitlements }]` (FREE, PRO, EQUIPE, EMPRESA) |
| GET | `/api/me/subscription` | — | `{ plan, planName, source, teamId, interval, status, seats, seatsUsed, currentPeriodEnd, cancelAtPeriodEnd, canManage, monthlyMinutes, minutesUsed, audioRetentionDays, audioReplay, entitlements, audioNotice, provider }` |
| GET | `/api/billing/status` | — | `{ checkoutOpen, message }`. `checkoutOpen=false` no beta sem Stripe (`message` traz o aviso para a página de planos) |
| POST | `/api/billing/checkout` | `{ plan, interval: "mensal"\|"anual", seats?, teamId? }` | `{ url }` do pagamento; `400` plano ou licenças inválidos, `404` equipe que não é sua, `409` já há assinatura ou checkout fechado no beta |
| POST | `/api/billing/portal` | — | `{ url }` do portal do cliente; `400` sem assinatura |
| POST | `/api/billing/webhook` | corpo cru do Stripe + header `Stripe-Signature` (público) | `200 { received: true }`; `400` assinatura inválida |
| PATCH | `/api/me` | `{ name?, notifyEmail? }` | `/api/me` atualizado |
| DELETE | `/api/me` | — | `204`: cancela a assinatura da pessoa e das equipes dela no gateway, depois exclui a conta e todos os dados (LGPD), e os tokens dela deixam de valer na hora. `409` se o cancelamento falhar (nada é apagado; pode tentar de novo) |
| POST | `/api/me/logout-all` | — | `204`: sai de todos os dispositivos. Todo token emitido antes, inclusive o desta chamada, passa a receber `401` (o front manda para o login). Um login novo volta a valer |
| POST | `/api/auth/logout` | — | `204` |
| POST | `/api/auth/refresh` | — (precisa do `Authorization`) | `200 { token, user }`: token novo, válido por mais 7 dias. A versão da sessão continua a mesma, então "sair de todos os dispositivos" e apagar a conta também derrubam o token renovado. Sem token ou com token vencido, `401` |

`user` = `{ id, name, email, avatarUrl }`. Quem entra pela primeira vez por e-mail tem `name` nulo; o onboarding pede o nome.

## Reuniões
| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| GET | `/api/meetings?q=&status=&limit=&before=` | — | `[{ id, title, type, durationSec, createdAt, status, speakers: [{ label, name, color }], source, snippet }]` (`speakers` é a lista, não a contagem; sem `step` ou `progress`). `q` procura, sem diferenciar maiúsculas, no título, no resumo, nas decisões, nas tarefas e na transcrição; `%` e `_` valem como letras. `snippet` traz cerca de 160 caracteres em volta da busca quando ela bateu fora do título, e `null` quando bateu no título ou `q` está vazio. Com `scope=equipe:{id}` a busca no conteúdo vale do mesmo jeito, só nas reuniões compartilhadas com a equipe. Paginada, mais novas primeiro: `limit` de 1 a 100 (padrão 50); quando há mais, o cabeçalho `X-Next-Cursor` traz o id para mandar em `before` e pegar a próxima página (sem o cabeçalho, acabou). Erros: `400` limite fora da faixa ou `before` que não é uma reunião do usuário |
| POST | `/api/meetings` | multipart: `file`, `title`, `type`, `source` (`upload` ou `extension`), `speakers?` (JSON `{"turns":[{name,startMs,endMs}]}` com quem o Meet mostrou falando; trechos inválidos são ignorados e um JSON quebrado só deixa a reunião sem nomes) | `201 { id, status: "QUEUED", queuePosition, etaText }`. Formatos: `mp3`, `m4a`, `wav`, `webm`, `ogg`, `mp4`, com MIME de áudio (MIME vazio é recusado; o front corrige pelo nome do arquivo). Erros: `403` cota do mês ou teto diário (a mensagem diz qual), `413` arquivo acima de 500 MB, `400` formato/tipo inválido, `429` acima de 5 envios por minuto ou 30 por hora do mesmo usuário (com `Retry-After` em segundos) |
| POST | `/api/meetings/live` | JSON opcional `{ title?, type? }` (`type` com os mesmos valores do upload; sem ele, `geral`) | `201 { id, status: "LIVE", nextSeq }`: abre a reunião ao vivo (planos pagos). Erros: `400` "Tipo de reunião inválido.", `402` com `code: "PLAN_REQUIRED"` no Grátis, `403` cota do mês |
| GET | `/api/meetings/{id}` | — | `{ id, title, type, status, durationSec, createdAt, speakers: [{ label, name, color }] (`color` é hex, ex. `#0F766E`), segments: [{ speaker, startSec, endSec, text }], summary, decisions: [string], tasks: [Task], queuePosition, etaText, errorCode, audioAvailable, audioExpiresAt, playbackAllowed, topics: [{ title, startSec, endSec }], openQuestions: [string], speakerStats: [{ label, seconds, percent, turns }], mine }` (`audioAvailable` = há áudio guardado dentro do prazo; `audioExpiresAt` = quando ele será apagado, ou `null` sem áudio; `playbackAllowed` = o plano da dona deixa ouvir de novo, só nos pagos. `queuePosition`/`etaText` só na fila ou processando; senão `null`. `errorCode` só quando `status` é `FAILED`; senão `null`. Ver [Códigos de falha](#códigos-de-falha-errorcode)) |
| PATCH | `/api/meetings/{id}` | `{ title?, summary?, speakers? }` | reunião atualizada |
| DELETE | `/api/meetings/{id}` | — | `204` |
| GET | `/api/meetings/{id}/audio` | header opcional `Range` | Áudio guardado (`audio/ogg`, ou o formato original se a conversão falhou), só para o dono. Aceita `Range` (`206` + `Content-Range`) para avançar e voltar no player. `404` se a reunião não é do usuário, não tem áudio ou ele venceu. `402` com `code: "PLAN_REQUIRED"` no plano Grátis (ouvir de novo é do Pro; apagar é sempre permitido). Exige `Authorization`: o front baixa com `fetch` e toca via `blob:` (a tag `<audio src>` não envia o header) |
| DELETE | `/api/meetings/{id}/audio` | — | `204`: apaga só o áudio; transcrição, resumo e tarefas ficam. `404` se não é do usuário ou não há áudio |
| GET | `/api/meetings/{id}/events` | SSE | evento `status` com `{ status, step, progress, queuePosition, etaText, errorCode }` (`errorCode` só em `FAILED`, senão `null`): `step` é texto (`PREPARE`, `TRANSCRIBE`, `DIARIZE`, `ALIGN`, `SUMMARIZE`, `SAVE`, `FINALIZE`, `DONE`) e `progress` vai de 0 a 100. O servidor consulta a cada 2 s e fecha em `DONE`/`FAILED`. Ao vivo manda também `live.segment`, `live.notes` e `live.paused` `{ paused }` (sem cota para transcrever ao vivo: o texto completo sai no fim; `GET /api/meetings/{id}/live` traz o mesmo `paused`). O texto ao vivo chega em blocos de 2 min. O front lê com `fetch` (EventSource não envia `Authorization`) |
| POST | `/api/meetings/{id}/reprocess` | — | `202 { id, status: "QUEUED", queuePosition, etaText }`. `409` se a reunião não falhou ou o áudio já foi apagado |
| POST | `/api/meetings/{id}/tasks` | `{ text, owner?, due? }` (`due` = `yyyy-mm-dd`) | `201 Task` |
| GET | `/api/meetings/{id}/share` | — | `200 ShareLink` do link ativo, ou `404` se não há link ou ele expirou |
| POST | `/api/meetings/{id}/share` | `{ includeTranscript?, expiresInDays? }` | `201 ShareLink`. Cria o link ou **substitui** o atual (token novo; o link antigo para de abrir). `409` se a reunião não está `DONE`. Ver [Compartilhar](#compartilhar-v02) |
| DELETE | `/api/meetings/{id}/share` | — | `204`: revoga o link (idempotente: `204` mesmo sem link) |

`status`: `QUEUED`, `PROCESSING`, `DONE` ou `FAILED`. `type`: `geral`, `daily`, `1:1`, `entrevista`, `aula` ou `cliente`.

**Id da reunião (#161):** é um UUID (ex.: `3f2b8c1e-…`), em `id` das respostas e no `{id}` das rotas `/api/meetings/{id}…`, inclusive ao vivo (`POST /api/meetings/live` devolve o UUID). Id que não é UUID ou que não existe ou não é do usuário: `404 { status: "erro", message: "Reunião não encontrada." }`. O número antigo não vale mais (saiu na última parte do #161). **Ids de equipe, convite e membro (#161):** também são UUID: `id` de `/api/teams`, `userId` dos membros, `id` e `teamId` dos convites, `teamId` em `/api/meetings/{id}/teams` e em `GET /api/me/subscription`, e o `id` das reuniões em `/api/teams/{id}/meetings`. Valem no `{id}`, `{userId}`, `{inviteId}` e `{teamId}` das rotas `/api/teams…`, `/api/team-invites…` e `/api/meetings/{id}/teams/{teamId}`, em `?scope=equipe:{id}` e no `teamId` do `POST /api/billing/checkout`. Id inválido ou desconhecido: `404` com "Equipe não encontrada.", "Convite não encontrado." ou "Essa pessoa não está na equipe."; um `scope` que não é `equipe:` + UUID dá `400`.

**Ids de tarefa e do histórico do Perguntar (#161):** `id` e `meetingId` das tarefas (em `/api/tasks`, `/api/meetings/{id}` e no MCP) e o `id` do histórico do Perguntar são UUID, e as citações do Perguntar trazem o UUID da reunião em `meetingId`. `PATCH /api/tasks/{id}` e `DELETE /api/ask/history/{id}` aceitam o UUID; id inválido ou desconhecido dá `404` ("Tarefa não encontrada." ou "Pergunta não encontrada.").

**Ids do robô, dos webhooks e dos tokens do MCP (#235):** só UUID, sem transição (esses ids nunca saíram em links nem na extensão). `id` e `meetingId` de `/api/bot/sessions…`, `sessionId` e `meetingId` de `/api/calendar/events`, `id` de `/api/webhooks` e das entregas, e `id` dos tokens em `/api/mcp`. Valem no `{id}` de `/api/bot/sessions/{id}`, `/api/webhooks/{id}…`, no `{deliveryId}` do reenvio e em `DELETE /api/mcp/tokens/{id}`. Número, id inválido, desconhecido ou de outra pessoa: `404` ("Sessão não encontrada.", "Webhook não encontrado.", "Entrega não encontrada." ou "Token não encontrado."). Nos eventos de webhook, `meeting.id` e o `id` das tarefas também são UUID, o link é `/app/reuniao/?id=<UUID>` e o cabeçalho `Ouvira-Delivery` leva o UUID da entrega. As rotas internas do serviço `bot/` (`/api/internal/bot…`, com `X-Bot-Token`) seguem com o id numérico da sessão.

**Eventos da agenda (#161):** o `id` de `/api/calendar/events` é UUID e vale no `{id}` de `PATCH /api/calendar/events/{id}`. Número, id inválido, desconhecido ou de outra pessoa: `404` ("Evento não encontrado."). **Feedback:** `meetingId` em `POST /api/feedback` é o UUID da reunião, e a resposta devolve o mesmo UUID.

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
| `NO_SPEECH` | A transcrição veio sem fala (menos de 5 palavras): silêncio, microfones fechados ou o robô sem som da chamada. Não chama a IA do resumo nem manda e-mail de "pronta" | "Não encontramos fala no áudio desta reunião." | Não (reenviar outro arquivo) |
| `INTERNAL` | Qualquer outra falha (inclui processamento travado) | "Algo deu errado ao processar. Tente reprocessar." | Sim |

Falta de cota da Groq na transcrição normalmente **não** vira falha: o job volta para a fila (`QUEUED`) e espera a próxima janela.

## Compartilhar (v0.2)
`ShareLink` = `{ url, includeTranscript, expiresAt }` (`expiresAt` em ISO 8601 ou `null` = sem validade).

**Criar (`POST /api/meetings/{id}/share`)**, só o dono e só com a reunião `DONE`:
- `includeTranscript`: booleano, padrão `false` (ausente ou `null` = `false`).
- `expiresInDays`: inteiro de **1 a 30** (o app oferece 7 e 30), ou `null`/ausente = **sem validade**. Fora disso: `400`.
- Cada POST gera um token novo, aleatório (32 bytes do `SecureRandom`, base64url, 43 caracteres), sem relação com o id da reunião. Há no máximo um link por reunião.
- `url` = `APP_URL` + `/c/#<token>` (ex.: `https://ouvira.app/c/#Zx3...`). O token vai no fragmento (`#`), que o navegador não manda ao servidor nem no `Referer`. A página pública lê `location.hash` e chama a rota abaixo.

**Link expirado** continua guardado até ser substituído ou revogado (para a página dizer "expirou"), mas o `GET` do dono responde `404` e o app oferece criar outro.

**Página pública: `GET /api/public/share/{token}`** (sem `Authorization`, sem cookies):

`200`:
```json
{
  "title": "Planejamento do Projeto X",
  "type": "geral",
  "createdAt": "2026-12-01T13:00:00Z",
  "durationSec": 4380,
  "speakers": [{ "label": "SPEAKER_00", "name": "Ana", "color": "#0F766E" }],
  "summary": "texto em markdown",
  "decisions": ["Entrega vai para 26/12"],
  "tasks": [{ "text": "Confirmar com o cliente", "owner": "Bruno", "due": "2026-12-05", "done": false, "startSec": 2615 }],
  "includeTranscript": true,
  "segments": [{ "speaker": "SPEAKER_00", "startSec": 12, "endSec": 40, "text": "..." }],
  "expiresAt": "2026-12-31T13:00:00Z"
}
```
- Com `includeTranscript: false`, `segments` vem `null` (a página mostra "o dono não incluiu a transcrição").
- Nunca traz id da reunião, id de tarefa, e-mail, nome ou qualquer dado da conta do dono. `owner` da tarefa é o responsável citado na reunião.

Erros (corpo `{ "status": "erro", "code", "message" }`; a página escolhe a mensagem pelo `code`, não pelo texto):

| HTTP | `code` | Quando |
|---|---|---|
| `410` | `SHARE_EXPIRED` | O link existe, mas passou de `expiresAt` |
| `404` | `SHARE_NOT_FOUND` | Token inexistente, revogado, substituído, reunião apagada ou conta excluída (não revela se o link já existiu) |
| `429` | `SHARE_RATE_LIMITED` | Mais de 30 acessos por minuto do mesmo IP |

Headers da rota pública (em todas as respostas, inclusive erros): `Cache-Control: no-store`, `X-Robots-Tag: noindex, nofollow`, `Referrer-Policy: no-referrer`. A página pública também deve usar `<meta name="robots" content="noindex">`.

**Apagar a reunião** (`DELETE /api/meetings/{id}`) ou **excluir a conta** (`DELETE /api/me`) apaga os links junto (`ON DELETE CASCADE`): o token passa a responder `SHARE_NOT_FOUND`.

### Transcrição para quem participou (#317)
Link público só com a transcrição, que vai por e-mail a quem esteve numa reunião agendada. Um por reunião, criado pela API (o dono não gera nem revoga), sem validade: vale enquanto a reunião existir.
- `url` = `APP_URL` + `/t/#<token>` (token como o do link de compartilhar: 43 caracteres base64url, no fragmento).
- **`GET /api/public/transcricao/{token}`** (sem `Authorization`, sem cookies), `200`:
```json
{ "title": "Planejamento do Projeto X", "createdAt": "2026-12-01T13:00:00Z", "durationSec": 4380,
  "speakers": [{ "label": "SPEAKER_00", "name": "Ana", "color": "#0F766E" }],
  "segments": [{ "speaker": "SPEAKER_00", "startSec": 12, "endSec": 40, "text": "..." }] }
```
- Sem resumo, decisões, tarefas, áudio, ids ou dados da conta do dono.
- Erros, headers e limite por IP iguais aos do link de compartilhar: `404 SHARE_NOT_FOUND` (token inexistente, reunião apagada ou ainda processando) e `429 SHARE_RATE_LIMITED`.

## Tarefas e Perguntar
| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| GET | `/api/tasks?done=` | — | `[Task]` |
| PATCH | `/api/tasks/{id}` | `{ done }` | `Task` |
| POST | `/api/ask` (**ainda não existe na API**) | `{ question }` | `{ answer, citations: [{ meetingId, meetingTitle, startSec, quote }] }` |

`Task` = `{ id, meetingId, meetingTitle, text, owner, due, done, startSec }`.

`Task` na API: `startSec` pode ser nulo (o front usa 0). `/ask` só funciona no modo demo até o backend implementar. `/share` existe na API desde a v0.2.

## Beta fechado (convites)
Com `ouvira.beta.invite-only=true` (`BETA_INVITE_ONLY`, padrão `false`), só entra pela primeira vez quem tem convite. **Quem já tem conta continua entrando** sem convite, e os e-mails de admin (`ADMIN_EMAILS`) também. Com a flag desligada, o cadastro é aberto e `inviteCode` é ignorado.

- O convite é de **uso único** e vale por `BETA_INVITE_DAYS` dias (padrão 14). O código tem 16 letras/números em 4 grupos (`ABCD-EFGH-JKMN-PQRS`); maiúsculas, minúsculas, espaços e hífens tanto faz.
- O e-mail de convite traz o código e o link `APP_URL/entrar?convite=<codigo>`. O front guarda o `convite` da URL e manda como `inviteCode` no `email/start`, no `email/verify` e no `google`.
- O convite **só vale para o e-mail convidado** (`Invite.email`), no login por e-mail e no Google. Os e-mails são comparados normalizados (sem espaços nas pontas, minúsculas). Com `inviteCode` de um convite pendente e outro e-mail: `403 INVITE_EMAIL_MISMATCH`, o convite **não** é consumido e a resposta não mostra o e-mail convidado.
- Sem `inviteCode`, vale o convite pendente do próprio e-mail (quem foi convidado pode só entrar com o e-mail convidado).
- O convite é consumido no primeiro login que cria a conta (`email/verify` ou `google`). O `email/start` só confere, não consome.
- **Privacidade (LGPD):** a API não revela se um e-mail está na lista de espera ou se já foi convidado. Sem `inviteCode` e sem convite pendente para o e-mail, a resposta é sempre `403 INVITE_REQUIRED` com a mesma mensagem: vale para quem não está na lista, para quem está e ainda não foi convidado e para quem tem convite expirado, usado ou revogado (essas situações só aparecem com o `inviteCode`, que só quem recebeu o e-mail tem). Mesmo status, mesmo corpo e a mesma consulta ao banco nos casos, para não haver diferença de tempo de resposta. A lista de espera não é consultada no login.

Erros de convite: `403 { status: "erro", message, code }`. Lista estável:

| `code` | Quando | Mensagem sugerida |
|---|---|---|
| `INVITE_INVALID` | `inviteCode` inexistente ou revogado | "Este convite não é válido. Confira o link do e-mail." |
| `INVITE_EXPIRED` | `inviteCode` de convite que passou da validade | "Este convite expirou. Peça um novo para a equipe." |
| `INVITE_ALREADY_USED` | `inviteCode` de convite já usado para criar uma conta | "Este convite já foi usado." |
| `INVITE_EMAIL_MISMATCH` | `inviteCode` válido, mas o login é com outro e-mail | "Este convite foi enviado para outro e-mail. Entre com o e-mail que recebeu o convite." |
| `INVITE_REQUIRED` | Sem `inviteCode` e sem convite pendente para o e-mail (esteja ou não na lista de espera) | "O Ouvira está em beta fechado. Se você estiver na lista, vai receber o convite por e-mail." |

`NOT_INVITED_YET` foi removido (revelava quem está na lista). Código desconhecido = tratar como `INVITE_REQUIRED`. Com `inviteCode`, primeiro vale o estado do convite (inexistente, usado, revogado, expirado); o e-mail só é comparado quando o convite está pendente.

## Feedback
| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| POST | `/api/feedback` (autenticado) | `{ text?, rating?, meetingId?, context? }` (`text` ou `rating`) | `201 { id, text, rating, meetingId, context, createdAt }` |
| GET | `/api/feedback` (autenticado) | — | `200 [{ id, text, rating, meetingId: null, context, createdAt }]`: só os feedbacks de quem pede, do mais antigo ao mais novo (usado em "Exportar meus dados") |
| POST | `/api/feedback/prompt` (autenticado) | — | `200 { show }`: reserva a única abertura automática da pergunta. `true` no máximo uma vez por pessoa, e nunca para quem já mandou feedback. `false`, sem gastar a vez, enquanto a pessoa pode estar gravando: reunião `LIVE`, robô na sala, ou `POST /api/meetings/live` chamado nas últimas 12 h (mesmo com `402`) sem uma reunião da extensão depois. `429` acima de 10/min |

- Nota ou texto basta; sem nenhum dos dois, `400`. `text`: até 2000 caracteres; vazio ou ausente fica `null`. `rating`: inteiro de 1 a 5 ou ausente.
- `context`: de qual tela veio, até 100 caracteres, só como chave curta (`app`, `/app/agenda/`, `extensao 0.3.0 · meet`); endereço, id ou texto livre dá `400`. O web manda uma chave fixa por tela (`web/lib/feedback.ts`: `/app/`, `/app/reuniao/`, `/app/agenda/`, …, ou `app` para tela sem pergunta própria), nunca o id da reunião nem a busca; a extensão manda `extensao <versão> · <plataforma>`.
- `meetingId`: tem de ser uma reunião do usuário; senão `404`. Se a reunião for apagada depois, o feedback fica com `meetingId: null`.
- Erros: `400` com a mensagem do campo; `429` acima de 10 envios por minuto por usuário.

## Admin
Rotas em `/api/admin/**` exigem o JWT de um usuário cujo e-mail está em `ADMIN_EMAILS` (separados por vírgula; vazio = ninguém é admin). Sem isso: `401` sem token, `404` ("Rota não encontrada.", igual a uma rota que não existe) com token de quem não é admin, para não confirmar que a rota existe. O papel vem do e-mail do JWT conferido a cada requisição contra a variável, então tirar um e-mail da lista corta o acesso na hora (sem segredo novo para vazar).

| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| POST | `/api/admin/invites` | `{ count }` (1 a 200) | `201 { invited: [Invite] }`: convida as `count` pessoas **confirmadas** mais antigas da lista de espera que ainda não foram convidadas nem têm conta, e manda o e-mail. Lista vazia se não houver ninguém |
| GET | `/api/admin/invites?status=` | — | `[Invite]`, mais novos primeiro. `status` opcional: `PENDING`, `USED`, `EXPIRED` ou `REVOKED` |
| POST | `/api/admin/invites/email` | `{ email }` (válido, até 254) | `201 Invite` **com `link`**: convida um e-mail específico, mesmo fora da lista de espera. Se já há convite pendente ou expirado para o e-mail, renova (código novo, como o reenvio); se foi revogado ou não existe, cria um novo. `409` se o e-mail já usou um convite. `400` se o e-mail for inválido |
| POST | `/api/admin/invites/{id}/resend` | — | `200 Invite`: gera **código novo** (o anterior deixa de valer), renova a validade e reenvia o e-mail. `409` se o convite foi usado ou revogado |
| POST | `/api/admin/invites/{id}/revoke` | — | `200 Invite` com `status: REVOKED`. `409` se já foi usado. Revogar duas vezes é idempotente |
| GET | `/api/admin/feedback?limit=` | — | `[{ id, userId, userEmail, text, rating, meetingId, context, createdAt }]`, mais novos primeiro. `text` é `null` quando a pessoa só deu a nota. `limit` padrão 100, máximo 500 |
| GET | `/api/admin/metrics?days=` | — | Métricas do beta na janela dos últimos `days` dias (1 a 90, padrão 7; dias em UTC, a janela começa à 00h UTC): `{ days, from, to, users: { total, newInWindow, activeInWindow }, meetings: { created, byStatus, bySource, failuresByErrorCode, successRate }, processing: { avgSeconds, p50Seconds, p95Seconds, avgAudioMinutes, queuedJobs, oldestQueuedSeconds }, usage: { audioMinutes, groqAudioSecondsToday, groqAudioDailyQuotaSeconds }, feedback: { count, avgRating, byContext: [{ context, count, avgRating }] }, daily: [{ date, meetingsCreated, meetingsDone, meetingsFailed, newUsers }] }`. `successRate` = DONE/(DONE+FAILED), de 0 a 1; tempos (do início do job até ficar pronto) e `avgRating` são `null` sem dados; falha sem código entra como `UNKNOWN`; `byContext` vai da tela com mais respostas para a com menos, com todas as versões da extensão em `extensao` e `context` `null` para feedback sem tela; `daily` traz um item por dia, com zeros. `days` fora de 1–90: `400` |

`Invite` = `{ id, email, status, createdAt, expiresAt, sentAt, usedAt, revokedAt, link, source }`. `source` é a origem do cadastro na lista de espera (`utm_source`, host de quem indicou ou `direto`; `null` em convite direto) e só vem preenchido na listagem. O código não fica guardado (só o hash): `link` (com o código) só vem preenchido na resposta de criar e de reenviar; nas listagens é `null`.

## Observabilidade
- Toda resposta traz o header `X-Request-Id`. Se a requisição mandar `X-Request-Id` (até 64 caracteres `A-Z a-z 0-9 . _ -`), o mesmo valor volta; senão a API gera um. O id vai para os logs (`requestId`); nos jobs da fila, os logs levam `jobId` e `meetingId`.


## Aceite de treino de IA (opcional, desligado por padrão)
| Método | Rota | Corpo | Resposta |
|---|---|---|---|
| GET | `/api/me/training-consent` | — | `{ accepted, acceptedAt, version, currentVersion }`. Sem aceite: `accepted: false`, `acceptedAt` e `version` `null`. `currentVersion` = versão do texto que o front deve mostrar (`TRAINING_CONSENT_VERSION`) |
| PUT | `/api/me/training-consent` | `{ accepted: boolean, version?: string }` | Mesmo formato do GET. Aceitar exige `version` igual a `currentVersion` (senão `400`); a data e a versão ficam gravadas, e cada aceite e revogação vai para um histórico. Aceitar de novo a mesma versão não muda nada. Revogar (`accepted: false`) limpa o aceite e marca as reuniões da pessoa como fora do treino |

O áudio fica guardado por `AUDIO_RETENTION_DAYS` (padrão 365) e um job diário apaga os vencidos. Excluir a conta (`DELETE /api/me`) apaga todos os áudios.

- **Descadastro** (sem login), link no rodapé de cada e-mail e no cabeçalho `List-Unsubscribe`:
  - `GET /api/public/descadastro?token=` → página HTML com o botão "Não quero mais receber" (não descadastra, porque antivírus de e-mail abrem os links sozinhos).
  - `POST /api/public/descadastro?token=` → descadastra e responde a página "Pronto, descadastrado". É o que o botão envia e o clique único do Gmail e do Outlook (`List-Unsubscribe-Post: List-Unsubscribe=One-Click`, RFC 8058).
  - Token inválido → `400` com página "Link inválido". O token é `<e-mail>.<HMAC>` com propósito próprio, não vale como token do resumo da semana.
  - Guarda só o SHA-256 do e-mail normalizado (tabela `email_suppression`). Quem está lá nunca recebe esse e-mail.
- **Envio** (sem ação do dono, sem opção de desligar por reunião): quando o processamento acaba, a API manda o e-mail `transcricao-participante` a cada convidado do evento da agenda que o robô viu na reunião.
  - O robô informa quem viu em **`POST /api/internal/bot/sessions/{id}/participants`** (`X-Bot-Token`, id numérico), corpo `{"names": ["Ana Souza", ...]}` (até 300 nomes de até 200 caracteres), resposta `204`. A lista substitui a anterior. Sem essa chamada, ninguém recebe.
  - Cruzamento: o nome visto tem de bater com o nome do convidado na agenda, ou com a parte antes do @ (`ana.souza@` vira "ana souza"), ignorando maiúsculas, acentos e parênteses no fim. Nome que bate com dois convidados não manda para nenhum.
  - Ficam de fora: reunião sem evento da agenda, o dono, o convidado marcado como "você" na agenda, quem se descadastrou e quem já recebeu essa reunião (tabela `participant_email_log`, só com o hash do e-mail).
  - Limite por dia (fuso do app): `PARTICIPANT_EMAIL_DAILY_CAP` (padrão 200). Desligar tudo: `PARTICIPANT_EMAIL_ENABLED=false`.
- **Envio manual (#503)**, só em reunião sem robô (áudio importado, gravação no navegador ou extensão), só o dono (outra pessoa recebe `404`):
  - `GET /api/meetings/{id}/participant-email` → `200 { "available": true|false }` (pronta, sem robô e envio ligado).
  - `POST /api/meetings/{id}/participant-email/send` com `{ "emails": [...] }` (1 a 50) → `200 { "sent": 2, "skipped": 1, "limit": null }` (`"DAY"`: teto de hoje; `"MEETING"`: 50 da reunião). `409` se não está disponível; `429` acima de 3 pedidos por minuto por usuário.
  - `sent` inclui, de propósito, quem se descadastrou (nada sai para essas pessoas): a resposta não revela descadastro. `skipped`: o dono, quem já recebeu, limite (50 por reunião; 50 por dia por dono, somando as reuniões; teto diário global).
  - A resposta vem antes do SMTP: os e-mails saem em segundo plano (fila de 100 pedidos; cheia, `429`). `sent` é pedido aceito, não entrega. Falha de SMTP ou reinício: o e-mail não sai, não há nova tentativa e o log não leva o endereço.
  - O e-mail diz que quem gravou informou a participação e não traz data. Botão: com `BETA_INVITE_ONLY=true`, lista de espera; senão, "Criar conta".
