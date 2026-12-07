# Plano de paridade com o read.ai

Escrito em 07/12/2026. É uma **proposta**: nada aqui foi implementado. Base: `docs/ouvira.md`, `docs/estado-do-desenvolvimento.md`, `docs/arquitetura-integracoes.md` e o código de `api/` e `extension/`.

Legenda de esforço: **P** = até 1 semana, **M** = 2 a 4 semanas, **G** = mais de 1 mês (uma pessoa).
Legenda de custo: ✅ cabe no free tier · ⚠️ custo variável (por uso) ou limite que estoura com volume · ⛔ **custo fixo ou quebra a regra do free tier**.
Fatos da web: cada um tem link. "(não verificado)" = só fonte secundária ou não abri a página oficial.

---

## Resumo em uma tabela

| # | Item | Esforço | Custo | Depende de |
|---|---|---|---|---|
| 1 | Robô entra pela agenda ou link (Meet, Teams; Zoom depois) | G | ⚠️ VM limita robôs simultâneos; ⛔ domínio próprio para a verificação do Google | 9, planos |
| 2 | Notas ao vivo | M | ⚠️ divide a cota da Groq | — |
| 3 | Perguntar sobre e-mails e mensagens | M (Outlook/encaminhar) a G (Gmail) | ⛔ Gmail exige avaliação CASA anual paga | integrações OAuth |
| 4 | Áudio para ouvir de novo só nos pagos | P | ✅ (economiza disco) | planos |
| 5 | Integrações completas, webhooks, MCP | G no total (P a M cada) | ✅ (Zapier e CRMs têm conta de dev grátis) | — |
| 6 | Workspaces com licenças pagas | M | ✅ | planos |
| 7 | Compartilhar: automático, privado ou link | M | ⚠️ cota de e-mail (100/dia) estoura | 1 (lista de participantes) |
| 8 | Resumo semanal às sextas | — (manter) | ⚠️ cota de e-mail | — |
| 9 | Robô se anuncia, anfitrião aprova, qualquer um tira | M | ✅ | 1 |
| 10 | Sentimento, engajamento e Coaching Trends (só texto) | P a M | ✅ | — |
| 11 | Planos pagos em reais | M (cobrança) | ⚠️ taxa por transação; ⛔ CNPJ/MEI tem DAS mensal | — |

---

## 1. Robô que entra nas reuniões (agenda ou link)

### O que muda no produto
- A pessoa conecta o Google Calendar ou o Outlook. O Ouvira lê os eventos com link de Meet, Teams ou Zoom.
- Regra de entrada por pessoa: "todas com link", "só as que eu organizo" ou "nenhuma, só quando eu pedir".
- Botão "Mandar o robô agora" com um link colado (sem agenda).
- O robô entra como convidado ("Ouvira de Fulano"), espera na sala de espera, grava o áudio e sai no fim.
- Ao sair, o áudio entra no pipeline atual. A reunião aparece na lista com origem "robô".
- A extensão continua como caminho grátis e sem robô.

### Arquitetura
**Novo serviço `bot/`** (container separado no `docker-compose`), em Java 21 com **Playwright for Java** + Chromium. Mantém a regra "sem Python". Chromium em modo com tela virtual (Xvfb), porque o modo headless é detectado com mais facilidade.

Captura do áudio: o robô carrega um script na página que reaproveita a lógica do `extension/src/offscreen.ts` (`MediaRecorder` em webm/opus sobre as faixas de áudio da chamada). Alternativa: PulseAudio virtual + ffmpeg. Os trechos sobem para a API a cada 30 s (o mesmo fluxo das notas ao vivo, item 2).

Peças novas:

| Peça | Papel |
|---|---|
| `provider/CalendarProvider` (interface) + `GoogleCalendarProvider`, `OutlookCalendarProvider` | OAuth, renovar token, listar eventos de uma janela |
| `provider/MeetingBot` (interface) + `MeetBot`, `TeamsBot`, `ZoomBot` | entrar, detectar sala de espera, ler o chat, sair |
| `service/CalendarSyncService` | `@Scheduled` a cada 10 min: busca eventos das próximas 24 h e agenda robôs. Polling é mais simples que webhooks de push (canais do Google expiram) |
| `service/BotService` | cria `bot_session`, agenda o job, recebe o áudio, aplica o item 9 |
| `controller/CalendarController`, `BotController` | só HTTP |

Fila: reaproveita a tabela `job` com `FOR UPDATE SKIP LOCKED`. Novo passo `BOT_JOIN` com `run_after = início − 1 min`. O worker do `bot/` só pega jobs `BOT_JOIN`; o `JobWorker` atual ignora esse passo. Ao terminar, o `bot/` chama `UploadService` (via rota interna) e o pipeline segue igual.

Migrações (V15+):
- `integration`: novas colunas `refresh_token_enc`, `token_expires_at`, `scopes` (agenda precisa de refresh token; o V13 não guarda). Novos tipos `GOOGLE_CALENDAR`, `OUTLOOK_CALENDAR` em `IntegrationType`.
- `calendar_event(id, owner_id, provider, external_id, starts_at, ends_at, title, meeting_url, platform, attendees_json, auto_join, UNIQUE(owner_id, provider, external_id))`.
- `bot_session(id, meeting_id, owner_id, calendar_event_id, platform, url, status, joined_at, left_at, error_code)`. Status: `AGENDADO`, `ENTRANDO`, `SALA_DE_ESPERA`, `GRAVANDO`, `RECUSADO`, `REMOVIDO`, `OPT_OUT`, `FIM`, `ERRO`.
- `app_user.bot_rule` (`todas`, `organizo`, `nenhuma`) e `bot_name`.

Rotas: `GET /api/calendar/{tipo}/connect` e `/callback` (reaproveita `OAuthStateService` e `TokenCipher`), `GET /api/calendar/events`, `PATCH /api/calendar/events/{id}` `{autoJoin}`, `POST /api/bot/join` `{url}`, `GET /api/bot/sessions/{id}`, `DELETE /api/bot/sessions/{id}` (tirar o robô).

### Fatos verificados

| Plataforma | Como o robô entra | Fonte |
|---|---|---|
| Google Meet | Como convidado; o anfitrião precisa admitir. Se a reunião não deixa externos "pedirem para entrar", o robô falha. Não existe API oficial para robôs entrarem. | [Recall.ai, FAQ do Meet](https://docs.recall.ai/docs/google-meet-faq), [Recall.ai, blog](https://www.recall.ai/blog/how-we-built-an-in-house-google-meet-bot), [Attendee, Meet](https://mintlify.com/attendee-labs/attendee/platforms/google-meet) |
| Google Meet Media API | Caminho oficial, mas em Developer Preview, exige que **todos** os participantes estejam inscritos, escopos restritos, e o Google anunciou desligamento em 15/01/2027. **Não usar.** | [Meet REST API release notes](https://developers.google.com/workspace/meet/release-notes?hl=en) (não verificado: li o resumo da busca, não a nota), [get started](https://developers.google.com/workspace/meet/media-api/guides/get-started) |
| Microsoft Teams | Convidado anônimo pelo navegador, cai no lobby. Depende da política do tenant permitir anônimos. | (não verificado) |
| Zoom | Meeting SDK. Desde 02/03/2026 exige token OBF para reuniões de outras contas, e um usuário que autorizou o app precisa estar na reunião. Exige revisão do app. Entrada anônima externa não funciona mais. | [FAQ OBF do Zoom](https://developers.zoom.us/docs/meeting-sdk/obf-faq/), [blog do Zoom](https://developers.zoom.us/blog/transition-to-obf-token-meetingsdk-apps/), [requisitos de revisão](https://developers.zoom.us/docs/distribute/sdk-feature-review-requirements/), [fórum](https://devforum.zoom.us/t/anonymous-join-exception/144677) |

Projetos abertos para estudar:

| Projeto | Licença | Situação | Uso sugerido |
|---|---|---|---|
| [Vexa](https://github.com/Vexa-ai/vexa) | Apache 2.0 (conferido no `LICENSE`) | Meet, Teams e Zoom; um Chromium por robô; serviços em Python | Referência de código (seletores, sala de espera, captura). Copiar trechos é permitido com aviso de licença. Adotar inteiro traria Python. |
| [Attendee](https://github.com/attendee-labs/attendee) | **Elastic License 2.0** (conferido no `LICENSE`) | Django + Redis; o README cita Zoom como suportado e ARM64 no roadmap | Evitar: a ELv2 proíbe oferecer o software como serviço gerenciado; ser parte de um SaaS fica em zona cinzenta. Sem ARM64. |

### Capacidade na VM (2 OCPUs, 12 GB)
- A Vexa cita por robô: 250m de CPU estável (pico 1 núcleo), 600 MB a 1 GB de RAM e 2 GB de `/dev/shm` (não verificado: vi no resumo da busca, a página [docs.vexa.ai/scaling](https://docs.vexa.ai/scaling) não mostrou os números).
- O orçamento atual já usa ~4 a 5 GB (Postgres, API, modelos ONNX). Sobram ~6 GB.
- **Estimativa: 2 a 3 robôs ao mesmo tempo**, com a diarização pausada enquanto houver robôs. A diarização é CPU pura e disputa os mesmos 2 núcleos.
- Regra proposta: limite global `BOT_MAX_CONCURRENT=2`; o pipeline pesado roda nas janelas sem robô. Excedente: robô recusado com aviso "use a extensão nesta reunião".

### Riscos
- **Termos de uso:** Google e Microsoft não oferecem API de robô; entrar automatizado pelo navegador é tolerado no mercado (read.ai, Otter, Fireflies), mas sem garantia. Mudanças de interface quebram o robô sem aviso.
- Detecção de robô do Google ([Recall.ai](https://docs.recall.ai/docs/google-meet-faq)) e desafios de login a partir de IPs de nuvem.
- Manutenção contínua de seletores CSS nas três plataformas.
- Zoom: a revisão do app pode demorar ou negar; a regra "um usuário que autorizou precisa estar na reunião" limita o uso.

### Agenda: escopos e verificação

| Fornecedor | Escopo | Classe | Exigência | Fonte |
|---|---|---|---|---|
| Google | `calendar.events.readonly` (ou o mais estreito `calendar.events.owned.readonly`) | **sensível** (não restrito) | Verificação do app pelo Google, sem custo e sem CASA; precisa de justificativa, vídeo de demonstração e domínio verificado. Antes disso: tela de "app não verificado" e limite de 100 usuários de teste. | [Sensitive scope verification](https://developers.google.com/identity/protocols/oauth2/production-readiness/sensitive-scope-verification), [Calendar auth](https://developers.google.com/calendar/api/auth) |
| Microsoft | `Calendars.Read` (delegada) | usuário pode consentir | Apps multilocatário criados após 08/11/2020 precisam de **publisher verification** para usuários de outras empresas consentirem. Exige conta no Microsoft Cloud Partner Program. Custo da conta: não confirmado. | [Publisher verification](https://learn.microsoft.com/en-us/entra/identity-platform/publisher-verification-overview), [blog Entra](https://techcommunity.microsoft.com/t5/microsoft-entra-blog/publisher-verification-and-app-consent-policies-are-now/ba-p/1257374) |

### Custo
- ⚠️ VM limita a 2 ou 3 robôs simultâneos. Com mais clientes, uma VM paga extra só para robôs (⛔ custo fixo, decidir depois de faturar).
- ⛔ A verificação do Google exige domínio próprio verificado no Search Console. O subdomínio DuckDNS dificilmente serve (não verificado). Comprar `ouvira.app` é custo anual pequeno.
- ✅ Groq: o áudio do robô consome a mesma cota que a extensão.

**Esforço: G** (agenda M, robô Meet M, Teams P a M, Zoom M + revisão).

---

## 2. Notas ao vivo

### O que muda no produto
- Durante a reunião, a tela mostra a transcrição chegando (atraso de ~30 a 60 s) e notas curtas atualizadas a cada ~5 min.
- Funciona pela extensão e pelo robô. Upload de arquivo continua só no fim.

### Arquitetura
- A extensão grava como hoje, mas também envia trechos: `POST /api/meetings/{id}/live/chunks` (multipart, `seq`, `startMs`). Uma reunião "ao vivo" nasce com `POST /api/meetings/live` (status `LIVE`).
- Os pedaços de `MediaRecorder` com `timeslice` não decodificam sozinhos (só o primeiro tem cabeçalho). Solução: o servidor concatena num arquivo crescente e usa ffmpeg para recortar a janela `[t − 2 s, t]` em Opus.
- `LiveTranscriptionService` manda a janela para o `SpeechToText` atual (Groq Whisper) e grava em `segment` com `speaker_id` nulo. Corta a sobreposição de 2 s por timestamp.
- `LiveNotesService`: a cada 5 min, chama o `LlmClient` com as notas anteriores + o texto novo. Usar um modelo pequeno (ex.: `llama-3.1-8b-instant`) para não gastar a cota do modelo de resumo.
- SSE: o `MeetingEventsService` já existe. Novos eventos `live.segment` e `live.notes`.
- No "Parar": o pipeline pula o TRANSCRIBE se os segmentos ao vivo cobrem a duração, roda DIARIZE no áudio inteiro, e o `Aligner` atribui falantes aos segmentos já gravados. Depois SUMMARIZE normal.
- Migração: `meeting.live_started_at`, `live_notes_md`; status `LIVE` no enum de status.

### Fatos verificados
- Groq Whisper (large-v3 e turbo): 20 pedidos/min, 2.000/dia, 7.200 s de áudio/hora, 28.800 s/dia. A página mostra esses números como do plano Developer; o plano grátis fica numa aba que não abri, mas bate com `docs/ouvira.md`. [Groq rate limits](https://console.groq.com/docs/rate-limits)
- Arquivo até 25 MB no plano grátis. [Groq speech-to-text](https://console.groq.com/docs/speech-to-text)
- Cobrança mínima de 10 s por pedido (não verificado). Com janelas de 30 s isso não pesa.
- **Reaproveitar os trechos evita custo dobrado:** o áudio é transcrito uma vez só. A diarização roda na VM (sem custo de API).

### Riscos
- Whisper em janelas curtas erra mais nas bordas (palavras cortadas). Sobreposição e corte por timestamp mitigam.
- Cada reunião ao vivo gasta 2 pedidos/min. Com 20 pedidos/min, cabem ~8 reuniões ao vivo ao mesmo tempo, e nenhum job em lote.
- O `GroqQuotaService` precisa reservar cota para reuniões ao vivo antes de aceitar novos jobs.

### Custo
- ⚠️ No free tier o teto continua ~8 h de áudio por dia para todos. Ao vivo não aumenta o gasto de áudio, mas adiciona chamadas de LLM.
- Proposta: notas ao vivo só nos planos pagos, que usam a Groq paga (ver item 11).

**Esforço: M.**

---

## 3. Perguntar sobre reuniões, e-mails e mensagens

### O que muda no produto
- O Perguntar (`AskService`) passa a buscar também em e-mails e mensagens que a pessoa autorizou.
- As citações mostram a origem: reunião (com tempo), e-mail (assunto e data) ou mensagem (canal).

### Arquitetura
- Generalizar a tabela `chunk`: novas colunas `source_type` (`MEETING`, `EMAIL`, `MESSAGE`) e `source_id`; `meeting_id` vira opcional. Nova tabela `external_doc(id, owner_id, source, external_id, title, author, sent_at, url, UNIQUE(owner_id, source, external_id))`.
- Interface nova `provider/DocumentSource` (`GmailSource`, `OutlookMailSource`, `SlackSource`, `ForwardedMailSource`): `listSince(cursor)`, `fetch(id)`.
- `DocumentSyncService` agenda jobs `DOC_SYNC` na tabela `job` (fila atual). Indexa com o `ChunkIndexer` e o `OnnxEmbedder` atuais.
- Filtro sempre por `owner_id`, como hoje. Janela padrão: últimos 90 dias, para conter disco e CPU.
- **Caminho barato sugerido: encaminhar e-mails.** Endereço `perguntar+<token>@ouvira.app` recebe e indexa só o que a pessoa encaminha. Sem escopo restrito do Google. Precisa de recebimento de e-mail (ex.: Cloudflare Email Routing para um Worker que chama a API; grátis, não verificado para este uso).

### Fatos verificados

| Fonte | Exigência | Custo | Link |
|---|---|---|---|
| Gmail (`gmail.readonly`) | Escopo **restrito**. Guardar ou transmitir os dados no servidor exige **avaliação de segurança CASA por terceiro aprovado, a cada 12 meses**. | ⛔ Fórum de 2024 cita US$ 540/ano (Tier 2, TAC Security); em 2019 falava-se em US$ 15 mil a 75 mil. Sem tabela oficial. | [Restricted scope verification](https://developers.google.com/identity/protocols/oauth2/production-readiness/restricted-scope-verification), [Security Assessment](https://support.google.com/cloud/answer/13465431), [fórum 2024](https://groups.google.com/g/google-apps-script-community/c/-A00Ngimg1A), [The Register 2019](https://www.theregister.co.uk/2019/02/11/google_gmail_developer) |
| Outlook (`Mail.Read`, Graph) | Delegada. Para usuários de outras empresas: publisher verification (mesma do item 1). Alguns tenants bloqueiam consentimento do usuário. | ✅ provável (custo do Partner Program não confirmado) | [Publisher verification](https://learn.microsoft.com/en-us/entra/identity-platform/publisher-verification-overview), [fórum Microsoft](https://techcommunity.microsoft.com/discussions/officegraph/getting-403-unauthorized-on-graph-api-mail-access-school-project-with-consent-gi/4425817) |
| Slack (`conversations.history`) | Apps distribuídos fora do Marketplace: **1 pedido/min e 15 mensagens por pedido** desde 29/05/2025. Inviável para indexar. Apps do Marketplace não têm esse limite. | ✅ (revisão do Marketplace é grátis, mas demora) | [Slack changelog](https://docs.slack.dev/changelog/2025/05/29/rate-limit-changes-for-non-marketplace-apps), [rate limits](https://docs.slack.dev/apis/web-api/rate-limits) |

### Riscos
- LGPD: e-mails têm dados de terceiros. Exigir aceite explícito, mostrar o que foi indexado e apagar tudo ao desconectar.
- Disco e CPU da VM: embeddings de e-mails crescem rápido. Limitar por plano (dias e quantidade).
- Cota de LLM do Perguntar não muda (a resposta é uma chamada só).

### Custo
- ⛔ **Gmail quebra a regra do free tier** (CASA anual). Começar por Outlook + encaminhamento.
- ✅ Outlook e encaminhamento.
- ✅ Slack só depois de aprovado no Marketplace; antes disso, só "enviar para" (já existe).

**Esforço:** M (Outlook + encaminhamento + generalizar `chunk`); +M para Gmail depois do CASA; +P para Slack após aprovação.

---

## 4. Áudio para ouvir de novo só nos planos pagos

### O que muda no produto
- Grátis: transcrição, resumo e tudo o mais ficam; o áudio some depois do processamento (ou após poucos dias, para permitir reprocessar).
- Pagos: áudio guardado 1 ano (como hoje), player e download.
- Ao rebaixar o plano: aviso e 30 dias de carência antes de apagar.

### Arquitetura
- `AudioService` calcula `meeting.audio_expires_at` pelo plano: `PlanService.audioRetentionDays(ownerId)` (0 a 7 dias no Grátis, 365 nos pagos).
- `MeetingAccess.requireAudioAccess` passa a checar também o direito do plano (`Entitlement.AUDIO_REPLAY`).
- Ao mudar de plano (webhook da cobrança), um job recalcula `audio_expires_at` das reuniões da pessoa.
- A purga diária atual já apaga os vencidos.

### Riscos
- **Muda a regra do `CLAUDE.md`** ("o áudio fica guardado na conta de quem gravou, com prazo de retenção"). O texto precisa dizer "nos planos pagos". Landing, telas da página 13 e `docs/ouvira.md` também falam em 1 ano para todos.
- Sem áudio, o Grátis não pode reprocessar uma reunião que falhou depois do prazo.

### Custo
✅ Reduz disco da VM.

**Esforço: P** (depois dos planos).

---

## 5. Integrações completas, webhooks e MCP

### O que muda no produto
- Enviar resumo, tarefas e notas para: Salesforce, HubSpot (CRM: nota na conta ou negócio), Jira, Asana (tarefas), Confluence (página).
- Webhooks de saída: "reunião pronta", "tarefa criada". Abrem caminho para Zapier, Make e n8n.
- App oficial no Zapier.
- Conector MCP: o Claude e o ChatGPT consultam as reuniões da pessoa.
- Gmail e Outlook: ver item 3 (leitura) e item 7 (envio).

### Arquitetura
- **Exportadores:** novas classes `provider/*Exporter` implementando `TaskExporter`, seguindo o passo a passo de `docs/arquitetura-integracoes.md`. `IntegrationType` ganha `SALESFORCE`, `HUBSPOT`, `JIRA`, `CONFLUENCE`, `ASANA`.
- Lacunas a fechar antes (já listadas no doc de integrações): **refresh token** (Salesforce, HubSpot, Atlassian e Asana expiram), marca de "já enviado" (`export_log(meeting_id, type, target_id, external_id, created_at)`), e retentativa pela fila `job` com passo `EXPORT`.
- **Envio automático:** `integration_rule(owner_id, type, target_id, content, auto)`; ao chegar em `DONE`, o `MeetingPipeline` agenda jobs `EXPORT`.
- **Webhooks:** `webhook_endpoint(id, owner_id, url, secret_enc, events, active)` e `webhook_delivery(id, endpoint_id, event, payload_json, status, attempts, next_try_at)`. Assinatura HMAC-SHA256 no cabeçalho. Entrega pela fila `job` com espera crescente.
- **Zapier:** app na Zapier Platform CLI usando a API pública + webhooks (REST hooks). Exige API documentada e login OAuth para terceiros (o Ouvira vira servidor OAuth; ver MCP abaixo).
- **MCP:** rota `/mcp` (HTTP streamable) na própria API, com OAuth 2.1 (o Ouvira como servidor de autorização). Ferramentas: `buscar_reunioes`, `ler_reuniao`, `perguntar`, `listar_tarefas`. Reaproveita `AskService`, `MeetingAccess` e `TaskService`. Uma biblioteca possível é o SDK Java do MCP (não verificado).

### Fatos verificados

| Serviço | Acesso de desenvolvedor | Observação | Link |
|---|---|---|---|
| Salesforce | Developer Edition grátis; Connected App com OAuth | O cliente precisa de edição com acesso à API (não verificado quais) | [Paragon](https://www.useparagon.com/blog/get-a-salesforce-developer-account-oauth-connected-app) |
| HubSpot | Conta de desenvolvedor grátis; app público com OAuth | Listar no Marketplace é opcional | [HubSpot OAuth](https://developers.hubspot.com/docs/api/working-with-oauth), [platform basics](https://developers.hubspot.com/developer-platform-basics) |
| Jira e Confluence | App OAuth 2.0 (3LO) no developer console | Um app só, distribuível; não pedir token ao cliente. Custo de distribuição não confirmado (provavelmente grátis). | [Atlassian 3LO](https://developer.atlassian.com/cloud/jira/platform/oauth-2-3lo-apps/) |
| Asana | App no developer console com OAuth | 150 pedidos/min em domínios grátis, 1.500 nos pagos | [Asana OAuth](https://developers.asana.com/docs/oauth), [rate limits](https://developers.asana.com/docs/rate-limits) |
| Zapier | Construir e publicar é grátis; o usuário paga o próprio plano Zapier | Exige app lançado ao público (não beta), API documentada; 90 dias de beta pública | [Zapier public integration](https://docs.zapier.com/platform/publish/public-integration), [requisitos](https://docs.zapier.com/platform/publish/integration-publishing-requirements) |
| Claude | Conectores personalizados por MCP remoto, inclusive no plano Free (1 conector); OAuth suportado | A conexão sai da nuvem da Anthropic: o `/mcp` precisa ser público em HTTPS | [Claude help](https://support.claude.com/en/articles/11175166) |
| ChatGPT | MCP no modo desenvolvedor / Plugins; OAuth suportado | Planos e telas mudando; conferir antes | [OpenAI developer mode](https://developers.openai.com/api/docs/guides/developer-mode), [OpenAI help](https://help.openai.com/articles/12584461) |

### Riscos
- Cada fornecedor é mais uma API para manter e testar. Nenhuma das três atuais foi testada contra o serviço real ainda.
- Salesforce: muitos clientes pequenos não têm edição com API.
- MCP e Zapier exigem o Ouvira como servidor OAuth (tokens, escopos, revogação): trabalho de segurança cuidadoso.

### Custo
✅ Tudo grátis do nosso lado. Os limites são dos planos dos clientes.

**Esforço:** webhooks P · MCP M · cada exportador P (HubSpot, Asana, Jira, Confluence) a M (Salesforce) · refresh token + retentativa M · Zapier M. **Total G.**

---

## 6. Equipes como Workspaces com licenças pagas

### O que muda no produto
- O dono cria um workspace, compra N licenças e distribui por e-mail.
- Papéis: dono (paga), admin, membro.
- Políticas do workspace: compartilhamento padrão (item 7), retenção do áudio, robô ligado ou não, integrações permitidas.
- Reuniões dos membros podem cair sozinhas no workspace (conforme a política).
- Um usuário pode ter conta pessoal grátis e uma licença de workspace.

### Arquitetura
- Evoluir `team` (V14) em vez de criar outra coisa: `team` ganha `plan`, `seats`, `billing_customer_id`, `policy_json`. `team_member.role` ganha `admin`.
- `subscription(id, owner_type USER|TEAM, owner_id, plan, seats, status, provider, provider_sub_id, current_period_end)`.
- `seat_assignment(team_id, user_id, assigned_at)`; contar licenças antes de aceitar convite (`TeamService`).
- `PlanService.entitlements(userId)`: une o plano pessoal e o do workspace. Todo controle de recurso pago passa por aqui.
- `MeetingAccess` já resolve leitura por equipe. Acrescentar: admin lê todas as reuniões do workspace (se a política permitir), áudio continua só da dona (ou admin, se a política permitir).
- Perguntar sobre o workspace: hoje as reuniões de equipe ficam fora de propósito. Incluir com filtro `meeting_team.team_id IN (equipes da pessoa)`.

### Riscos
- Migração de dados das equipes existentes (V14) para o novo modelo: viável, ainda não há usuários reais.
- Regras de privacidade entre membros: definir com cuidado o que o admin vê.

### Custo
✅ Nada novo. A cobrança por licença é do item 11.

**Esforço: M.**

---

## 7. Compartilhar como o read.ai

### O que muda no produto
Três modos, com padrão na conta (ou no workspace) e troca por reunião:

| Modo | O que acontece |
|---|---|
| Privado | Só a dona (e o workspace, se a política mandar) |
| Enviar aos participantes | Ao ficar pronta, cada participante recebe o resumo por e-mail com link |
| Link | Como hoje: link com validade, transcrição opcional |

### Arquitetura
- `meeting.share_mode` (`PRIVADO`, `PARTICIPANTES`, `LINK`) e `app_user.default_share_mode`.
- `meeting_participant(meeting_id, email, name, source CALENDAR|MANUAL|BOT_CHAT)`: vem do `calendar_event.attendees_json` (item 1) ou digitado pela dona.
- `MeetingNotifier` ganha "enviar aos participantes". Cada e-mail leva um link de `share_link` próprio (reaproveita `ShareService`) e descadastro (reaproveita `UnsubscribeTokens`).
- Regra de segurança: com domínio diferente do da dona, pedir confirmação na primeira vez.

### Riscos
- Mandar resumo para quem não quer: precisa de descadastro por remetente.
- Participantes erram de e-mail na agenda; reuniões sem agenda exigem digitar.

### Custo
⚠️ **Oracle Email Delivery grátis tem 100 e-mails/dia** (`docs/ouvira.md`). Com 5 participantes por reunião, isso dá ~20 reuniões/dia para todos, junto com códigos de login e o resumo semanal. Alternativas grátis com cota maior existem (não verificado), mas o volume real pede um serviço pago por uso quando houver clientes.

**Esforço: M** (P sem a parte da agenda).

---

## 8. Resumo semanal às sextas

Manter como está (`WeeklyDigestService`, sextas 17h). Acréscimos baratos:
- Seção "tendências do coach" (item 10).
- Versão do workspace para admins (opcional).

⚠️ Divide a cota de 100 e-mails/dia com o item 7. **Esforço: P** para os acréscimos.

---

## 9. Saída do participante igual ao read.ai

### O que o read.ai faz (verificado)
- Qualquer participante pode tirar o robô, sem aprovação do anfitrião, digitando "Opt Out" no chat ou clicando no link de opt-out que o robô posta. O robô sai e **apaga tudo** que captou; nenhum relatório é gerado. [read.ai, opt-out](https://support.read.ai/hc/en-us/articles/52118782802579-How-to-Stop-or-Opt-Out-of-a-Read-AI-Recording-Read-AI)
- "Read Stop" para a gravação e guarda o que já foi captado. (mesma fonte)
- O anfitrião admite o robô como qualquer convidado e pode removê-lo. [read.ai, admitir e remover](https://support.read.ai/hc/en-us/articles/47039983705235-Admitting-and-Removing-Read-from-a-Meeting)

### O que muda no produto (igual)
- Ao entrar, o robô posta no chat: "Olá, sou o Ouvira e estou gravando para Fulano. Para eu sair e apagar esta gravação, escreva **sair** ou clique: <link>". Repete a mensagem quando alguém novo entra (se der para detectar).
- Entrada pela sala de espera: a aprovação do anfitrião é a própria admissão. Se recusado ou sem admissão em 10 min, desiste (`RECUSADO`).
- "sair" ou "opt out" no chat, ou o link: o robô sai e a reunião é **apagada** (áudio, segmentos, resumo, chunks). A dona recebe aviso "um participante pediu para sair; nada foi guardado".
- "parar" no chat: para de gravar e guarda o que já tem (como o "Read Stop").
- Removido pelo anfitrião: guarda o que já captou e marca `REMOVIDO` (comportamento do read.ai neste caso: não verificado).
- Anúncio falado (voz) fica de fora no início: injetar áudio no Chromium é mais trabalho. Avaliar depois.

### Arquitetura
- `MeetingBot` lê o chat pelo DOM e emite eventos (`ChatCommand.SAIR`, `PARAR`). `BotService` trata.
- Link público: `GET /api/public/bot/{token}/sair` com token HMAC (mesmo padrão de `UnsubscribeTokens`), página estática simples no web. Liberado no `SecurityConfig` como o callback OAuth.
- Apagar: reaproveitar a exclusão de reunião existente (`ON DELETE CASCADE` em `meeting`) + apagar o arquivo pelo `AudioStorage` + trechos ao vivo. Registrar só `bot_session.status = OPT_OUT` sem conteúdo.
- Trechos já enviados para a Groq: a Groq diz não treinar com os dados; não há o que apagar lá.

### Riscos
- Ler o chat depende do DOM de cada plataforma (quebra com mudanças).
- Pessoa que entra depois pode não ver a mensagem: repetir periodicamente (ex.: a cada 15 min) ajuda.

### Custo
✅ **Esforço: M** (junto com o robô; não lançar o robô sem isto).

---

## 10. Sentimento, engajamento e Coaching Trends (sem vídeo)

### Parecer
**Viável e barato, só com texto.** Recomendo incluir, com o rótulo "estimativa a partir da fala". Não dá para medir reação de quem só ouve calado: sem vídeo, "engajamento de quem ouve" vira participação (perguntas, falas curtas de concordância, reações no chat pelo robô).

### Como
| Métrica | Origem | Custo |
|---|---|---|
| Sentimento por falante e da reunião (−1 a 1, com 1 frase de motivo) | Mais um campo no JSON do SUMMARIZE (mesma chamada à Groq, ~+300 tokens de saída) | ✅ desprezível |
| Momentos de tensão ou entusiasmo (com tempo) | Mesmo pedido, ao lado de `topics` | ✅ |
| Engajamento por falante (0 a 100) | Heurística sem LLM em `SpeechCoach`: fatia de fala, número de turnos, perguntas feitas, falas curtas de concordância ("uhum", "certo", "isso"), interrupções | ✅ zero |
| Engajamento de quem ouve | Turnos curtos e perguntas + reações e mensagens no chat (só no robô) | ✅ |
| Coaching Trends | Já existe `GET /api/me/coach/trends` (últimas 10 reuniões, em Java). Evoluir para agregação SQL por semana sobre `coach_report.report_json` (JSONB) + os novos campos, com período escolhido (4, 12, 26 semanas) | ✅ |

Arquitetura: `summary.sentiment_json` (V15+), `SpeechCoach.VERSION` sobe para recalcular, novo `GET /api/me/coach/trends?semanas=12`, gráfico na aba Coach. Prompts em `prompts/formato.txt` e `regras.txt`.

### Riscos
- Sentimento por LLM em PT-BR coloquial erra (ironia). Mostrar como estimativa e permitir ocultar.
- Ética: "nota de engajamento" de colegas pode constranger. Mostrar por padrão só as próprias métricas; as dos outros só para a dona e com aviso.

**Esforço:** P (sentimento no resumo + heurística) · P a M (trends SQL + tela).

---

## 11. Planos em reais e cobrança

### Preços do read.ai (para comparar)
Fonte secundária (não abri a página oficial): Pro US$ 15 (anual) / 19,75 (mensal); Enterprise US$ 22,50 / 29,75; Enterprise+ US$ 29,75 / 39,75, mínimo de 5 licenças; Grátis com 5 reuniões/mês de até 1 h. [activepieces](https://www.activepieces.com/blog/read-ai-pricing-free-pro-and-enterprise-plans-2026), [dupple](https://dupple.com/learn/read-ai-pricing)

**Câmbio assumido: US$ 1 = R$ 5,70** (dólar à vista em 04/12/2026, [IstoÉ Dinheiro](https://istoedinheiro.com.br/dolar-hoje-04-dezembro-2026-payroll)).

| read.ai | Anual | Mensal |
|---|---|---|
| Pro | R$ 85,50 | R$ 112,60 |
| Enterprise | R$ 128,25 | R$ 169,60 |
| Enterprise+ | R$ 169,60 | R$ 226,60 |

### Proposta de planos Ouvira (por usuário/mês)

| | **Grátis** | **Pro** | **Equipe** | **Empresa** |
|---|---|---|---|---|
| Preço mensal | R$ 0 | **R$ 39** | **R$ 59** | **R$ 89** |
| Preço no anual | — | R$ 29 | R$ 45 | R$ 69 |
| vs. read.ai mensal equivalente | — | −65% (Pro) | −65% (Enterprise) | −61% (Enterprise+) |
| Licenças mínimas | 1 | 1 | 3 | 10 |
| Minutos de reunião/mês | 300 (5 h), até 1 h cada | 1.200 (20 h) | 2.400 (40 h) por licença | 6.000 (100 h), uso justo |
| Entrada | Extensão e upload | + robô por agenda e link | + robô | + robô |
| Notas ao vivo | — | Sim | Sim | Sim |
| Áudio para ouvir de novo | Não (apagado após processar) | 1 ano | 1 ano (política do workspace) | Retenção configurável |
| Perguntar | Só reuniões | Reuniões + Outlook + e-mails encaminhados | + reuniões do workspace | + Gmail (se o CASA for pago) e Slack |
| Integrações | Notion, Trello, Slack (envio manual) | Todas, envio automático, webhooks, MCP | + Salesforce e HubSpot | Todas + auditoria de envios |
| Compartilhar | Link | Privado, participantes, link | + política do workspace | + domínios permitidos |
| Coach | Por reunião | + Coaching Trends, sentimento | + visão do time (opt-in) | + visão do time |
| Resumo semanal | Sim | Sim | Sim + do workspace | Sim + do workspace |
| Workspace e licenças | — | — | Sim, admin | Sim, vários admins, SSO depois |

Conta de margem (Pro, 20 h usadas): Groq paga ≈ 20 × US$ 0,05 ≈ US$ 1 (R$ 6); taxa do cartão ≈ R$ 2. Sobra ~R$ 31 para VM e e-mail. Proposta, não decisão.

### Cobrança sem mensalidade fixa

| Gateway | Cartão | Pix | Recorrência | Mensalidade | Fonte |
|---|---|---|---|---|---|
| Stripe Brasil | 3,99% + R$ 0,39 | 1,19% | Stripe Billing: +0,7% do volume | Não | [stripe.com/br/pricing](https://stripe.com/br/pricing) (verificado) |
| Asaas | ~2,99% + R$ 0,49 (não verificado) | R$ 1,99 por Pix (promo R$ 0,99 por 3 meses) | Assinaturas; Pix Automático sem custo extra, exige CNPJ com 6 meses | Não | [asaas.com/precos-e-taxas](https://www.asaas.com:443/precos-e-taxas), [blog Asaas](https://blog.asaas.com/taxas-asaas/) |
| Mercado Pago | ~3,99% no link (não verificado) | ~0,99% (não verificado) | Planos de assinatura com cartão, Pix e boleto | Não | [Mercado Pago assinaturas](https://www.mercadopago.com.br/ferramentas-para-vender/assinaturas?code=point_org) |

Recomendação: **Stripe** se o mais importante for API, assinatura por licença e portal do cliente prontos; **Asaas** se o Pix recorrente e a nota fiscal pesarem mais. Os dois cabem sem mensalidade.

### Arquitetura
- Interface `provider/BillingGateway` (`StripeBilling` ou `AsaasBilling`): `checkoutUrl(plan, seats)`, `portalUrl`, `verifyWebhook`.
- `BillingController`: `POST /api/billing/checkout`, `GET /api/billing/portal`, `POST /api/public/billing/webhook` (assinatura verificada).
- Tabelas: `subscription` (item 6), `billing_event(id, provider, external_id UNIQUE, type, payload_json, processed_at)` para idempotência.
- `PlanService` + enum `Plan` e `Entitlement` (`AUDIO_REPLAY`, `BOT`, `LIVE_NOTES`, `ASK_EMAIL`, `INTEGRATIONS_FULL`, `CRM`, `WORKSPACE`). Os limites mensais atuais (`UsageService`, `QueueService`) passam a ler do plano.

### O que muda quando houver clientes pagos
- **Groq paga (plano Developer, por uso, sem mensalidade):** Whisper Large v3 Turbo US$ 0,04/hora; `gpt-oss-120b` US$ 0,15 / 0,60 por milhão de tokens (entrada/saída), com relato de aumento da entrada para US$ 0,33 em 01/12/2026 (não verificado). Limites bem maiores. [groq.com/pricing](https://groq.com/pricing), [pricingsaas](https://pricingsaas.com/companies/groq/diffs/2026D335). ⚠️ custo variável.
- Separar as contas: usuários grátis na chave grátis, pagos na chave paga. O `GroqQuotaService` passa a ter duas cotas.
- **VM:** sem o teto da Groq, o gargalo vira a CPU (diarização, um job por vez, e 2 a 3 robôs). Estimativa grosseira: algumas dezenas de usuários ativos. Depois disso, ⛔ VM paga extra (decidir depois de faturar, como manda a memória "Oracle primeiro").
- **E-mail:** sair dos 100/dia (⛔ ou ⚠️ conforme o serviço).
- ⛔ **Formalização:** receber por gateway como empresa exige CNPJ. MEI tem DAS mensal fixo (~R$ 80, não verificado) e teto de faturamento. Nota fiscal de serviço também.

**Esforço: M** (cobrança + `PlanService` + telas de plano).

---

## Roteiro em fases

Pré-requisito (fora deste plano): subir a VM e validar o fluxo real (extensão → DONE), como em `docs/estado-do-desenvolvimento.md`.

| Fase | Conteúdo | Por que aqui | Esforço |
|---|---|---|---|
| **1. Planos e base** | Item 11 (cobrança, `PlanService`, preços); item 4 (áudio por plano); item 10 (sentimento + trends); webhooks de saída e MCP (item 5, parte barata); modos Privado e Link do item 7 | Itens 4 e 6 dependem de planos. 10 e webhooks são baratos e diferenciam. | M a G |
| **2. Robô e agenda** | Item 1 (Google Calendar, Outlook, robô Meet e Teams, link avulso); item 9 junto; item 7 "enviar aos participantes" com a lista da agenda | Maior valor percebido; precisa de planos para limitar robôs; 9 é condição para lançar | G |
| **3. Ao vivo e workspaces** | Item 2 (extensão primeiro, depois robô); item 6 (licenças, admin, políticas, Perguntar no workspace) | Ao vivo reaproveita o envio em trechos do robô; workspace precisa da cobrança por licença | M + M |
| **4. Integrações** | Refresh token, `export_log`, retentativa; HubSpot, Jira, Confluence, Asana, Salesforce; app no Zapier (depois dos webhooks e do OAuth do MCP) | Cada um é pequeno, mas exige a base de tokens renováveis | G |
| **5. Perguntar em e-mails e mensagens** | Generalizar `chunk`; encaminhamento + Outlook; Slack após o Marketplace; Gmail só após decidir o CASA | Depende de decisões de custo e de aprovações externas | M a G |
| **6. Zoom** | `ZoomBot` com Meeting SDK, OBF e revisão do app | Exige revisão do Zoom e usuário autorizador na reunião; até lá, a extensão cobre o Zoom web | M |

---

## Decisões que o fundador precisa tomar

1. **Gmail:** pagar a avaliação CASA anual (de ~US$ 540 a bem mais; sem preço oficial) ou começar só com Outlook + encaminhamento de e-mails?
2. **Áudio no plano Grátis:** apagar logo após processar, ou guardar poucos dias (ex.: 7) para reprocessar? Qualquer opção **muda a regra do `CLAUDE.md`** e textos da landing e das telas (hoje "1 ano para todos").
3. **Preços:** aprovar, ajustar ou trocar a tabela proposta (R$ 0 / 39 / 59 / 89 por usuário/mês; anual R$ 29 / 45 / 69) e os limites de minutos.
4. **Gateway:** Stripe (API e licenças prontas) ou Asaas (Pix recorrente, nota fiscal)?
5. **CNPJ:** abrir MEI (ou outro tipo) agora para receber? Tem custo mensal fixo.
6. **Plataformas do robô:** Meet + Teams primeiro e Zoom depois (recomendado)?
7. **Robô próprio em Java (Playwright) ou adotar a Vexa** (Apache 2.0, mas traz Python e quebra a regra "sem Python")?
8. **Domínio próprio:** comprar `ouvira.app` agora? A verificação do Google (agenda) e o e-mail de encaminhamento dependem disso.
9. **Limite de robôs:** aceitar 2 simultâneos na VM grátis e recusar o excedente com aviso, até haver receita para outra VM?
10. **Notas ao vivo só nos pagos?** (recomendado, para não dividir a cota grátis da Groq).
11. **E-mail:** quando passar dos 100/dia, qual serviço pago por uso adotar?
12. **Visão de engajamento dos colegas:** só a pessoa vê as próprias métricas, ou a dona da reunião e admins também?

---

## O que quebra o free tier ou tem custo fixo

| Item | Tipo | Quando |
|---|---|---|
| Avaliação CASA do Gmail | ⛔ fixo anual | só se o Gmail entrar no Perguntar |
| Domínio próprio | ⛔ fixo anual (pequeno) | para verificar o app no Google (agenda) e receber e-mails |
| CNPJ / MEI | ⛔ fixo mensal | para cobrar como empresa |
| Groq paga | ⚠️ variável, sem mensalidade | ao ter clientes pagos |
| Taxas do gateway | ⚠️ por transação | ao cobrar |
| E-mail acima de 100/dia | ⚠️ ou ⛔ conforme o serviço | com "enviar aos participantes" e mais usuários |
| VM extra para robôs e diarização | ⛔ fixo mensal | quando 2 a 3 robôs simultâneos não bastarem |
| Microsoft Cloud Partner Program | custo não confirmado | para a verificação de publisher (agenda e e-mail do Outlook) |
| Chrome Web Store | ⛔ taxa única (já prevista) | publicar a extensão |

## Decisões tomadas (07/12/2026)
- Áudio no plano Grátis: guardado por 7 dias. Nos pagos: 1 ano, com player. Ouvir de novo é recurso pago.
- Preços aprovados como propostos: Pro R$ 39 (anual R$ 29), Equipe R$ 59 (anual R$ 45, mín. 3), Empresa R$ 89 (anual R$ 69, mín. 10), por usuário/mês.
- Cobrança: Stripe.
- Perguntar em e-mails: começar pelo Outlook e pelo encaminhamento de e-mails; Gmail direto só depois de faturar (auditoria CASA).
- Padrões adotados até decisão em contrário: robô próprio em Java (sem Python), Meet e Teams primeiro e Zoom por último, até 2 robôs simultâneos, notas ao vivo só nos planos pagos.
