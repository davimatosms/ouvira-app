# Arquitetura das integrações (Notion, Trello, Slack, webhooks e MCP)

Estado em 04/12/2026. Tudo abaixo existe no código de `api/` e `web/`; **nada foi testado contra os serviços reais** (só com servidor simulado nos testes `NotionExporterTest`, `TrelloExporterTest`, `SlackExporterTest`, `IntegrationServiceTest`, `IntegrationControllerTest`). Visão geral do produto: `docs/ouvira.md`. Estado de cada funcionalidade: `docs/estado-do-desenvolvimento.md`.

## O que o usuário consegue fazer

Conectar o Notion, o Trello ou o Slack uma vez (tela Conta, aba de integrações) e, de cada reunião pronta, usar "Enviar para...":
- **Tarefas** pendentes: uma página (Notion) ou um card (Trello) por tarefa, até 50; uma mensagem com a lista (Slack).
- **Resumo**: uma página, um card ou uma mensagem com resumo, decisões e link para a reunião.

Design: página "13 · App web: novos recursos" do FigCraft, quadros "06 · enviar para" e "07 · enviar para, enviado" (`docs/design/app-web-novos/`). Telas no código: `web/components/app/IntegracoesView.tsx` (retorno do OAuth em `/app/integracoes`), `ExportModal.tsx` e a seção de integrações da conta (`AccountExtras.tsx`). Cliente HTTP: `web/lib/api.ts` (`integrations`, `connectIntegration`, `sendTrelloToken`, `disconnectIntegration`, `integrationTargets`, `sendTo`; todos com versão demo).

## Peças (backend)

| Peça | Arquivo em `api/src/main/java/app/ouvira/api/` | Papel |
|---|---|---|
| Controller | `controller/IntegrationController` | só HTTP |
| Serviço | `service/IntegrationService` | regras: disponibilidade, dono, montar o `Payload`, chamar o exporter |
| Interface | `provider/TaskExporter` | contrato por fornecedor |
| Implementações | `provider/NotionExporter`, `TrelloExporter`, `SlackExporter` | chamadas às APIs |
| Utilidades | `provider/ProviderCalls` | timeouts (10 s conectar, 30 s ler), tradução de erros HTTP, `cut` e `enc` |
| Cifra | `service/TokenCipher` | AES-256-GCM |
| State do OAuth | `service/OAuthStateService` | HMAC-SHA256, 10 minutos |
| Entidade e repositório | `model/Integration`, `model/IntegrationType`, `repository/IntegrationRepository` | persistência |
| Erros | `exception/IntegrationProviderException` (`Kind`: `AUTH`, `RATE_LIMIT`, `BAD_TARGET`, `FAILED`), `IntegrationUnavailableException`, `IntegrationExceptionHandler` | respostas em PT-BR |
| Config | `application.yml`, chaves `ouvira.integrations.*` | variáveis de ambiente |

Os exporters são beans do Spring; o `IntegrationService` recebe a lista (`List<TaskExporter>`) e indexa por `type()`. Um serviço só aparece como disponível se `exporter.available()` (variáveis do serviço preenchidas) **e** `TokenCipher.enabled()` (chave de cifragem válida).

## Fluxos

### Conectar (Notion e Slack: OAuth com redirecionamento)

```mermaid
sequenceDiagram
    participant U as Usuário (web)
    participant API as API Ouvira
    participant S as Notion ou Slack
    U->>API: GET /api/integrations/{tipo}/connect (JWT)
    API->>API: OAuthStateService.issue(userId, tipo) assina o state
    API-->>U: { url } de autorização
    U->>S: abre a url e autoriza
    S-->>U: 302 para PUBLIC_API_URL/api/integrations/{tipo}/callback?code&state
    U->>API: GET callback (sem JWT)
    API->>API: verify(state): assinatura, validade, tipo
    API->>S: troca o code pelo token
    API->>API: TokenCipher.encrypt(token, "userId:TIPO") e grava em integration
    API-->>U: 302 para APP_URL/app/integracoes?tipo={tipo}&status=ok|negado|erro
```

### Conectar (Trello: token no fragmento da URL)

```mermaid
sequenceDiagram
    participant U as Usuário (web)
    participant API as API Ouvira
    participant T as Trello
    U->>API: GET /api/integrations/trello/connect
    API-->>U: { url } https://trello.com/1/authorize?expiration=never&scope=read,write&response_type=token&callback_method=fragment&return_url=APP_URL/app/integracoes?tipo=trello
    U->>T: autoriza
    T-->>U: APP_URL/app/integracoes?tipo=trello#token=...
    U->>API: POST /api/integrations/trello/token { token } (JWT)
    API->>T: GET /1/members/me (valida o token, pega o nome)
    API->>API: cifra e grava em integration
    API-->>U: IntegrationResponse
```

O token do Trello nunca passa pelo servidor na ida (o fragmento `#` não é enviado ao servidor); o front lê e entrega por `POST`.

### Enviar

```mermaid
sequenceDiagram
    participant U as Usuário (web)
    participant API as API Ouvira
    participant S as Notion, Trello ou Slack
    U->>API: GET /api/integrations/{tipo}/targets
    API->>S: lista databases, listas ou canais
    API-->>U: [{ id, name, detail }]
    U->>API: POST /api/meetings/{id}/export { tipo, targetId, conteudo }
    API->>API: reunião é da pessoa e está DONE? token decifrado?
    API->>API: monta Payload (resumo, decisões, tarefas pendentes, link /app/reuniao/?id=<UUID>)
    API->>S: cria páginas, cards ou mensagem
    API-->>U: { tipo, conteudo, created, url }
```

O envio é **síncrono** dentro da requisição (não passa pela fila de jobs, que é só do pipeline de áudio).

## Rotas (`IntegrationController`)

Todas exigem `Authorization: Bearer <jwt>`, exceto o callback (liberado em `SecurityConfig`). `{tipo}` é `notion`, `trello` ou `slack` (`IntegrationType.path()`); tipo desconhecido responde `404`.

| Método e caminho | Função |
|---|---|
| `GET /api/integrations` | os três serviços: `{tipo, name, available, connected, account, connectedAt}` |
| `GET /api/integrations/{tipo}/connect` | `{url}` de autorização |
| `GET /api/integrations/{tipo}/callback?code&state&error` | público; grava o token e responde `302` para o front |
| `POST /api/integrations/{tipo}/token` `{token}` | só Trello (outros tipos: `400`); devolve o objeto do serviço |
| `DELETE /api/integrations/{tipo}` | `204`, idempotente |
| `GET /api/integrations/{tipo}/targets` | `[{id, name, detail}]` |
| `POST /api/meetings/{id}/export` `{tipo, targetId, conteudo: "tarefas"\|"resumo", reenviar?}` | `{tipo, conteudo, created, url}` (`url` nula no Slack); `409 EXPORT_ALREADY_SENT` se já houve envio igual e `reenviar` não veio `true` |

Erros: `503 INTEGRATION_UNAVAILABLE` (faltam variáveis ou chave), `404` reunião de outra pessoa, `409` reunião não pronta ou serviço não conectado, `409 INTEGRATION_RECONNECT` (token revogado, vencido ou ilegível), `429` limite do serviço, `400` destino inexistente, sem tarefas pendentes, sem resumo ou conteúdo inválido, `502` falha ou tempo esgotado. Mensagens em PT-BR, sem corpo do serviço nem token.

## Modelo de dados (V13)

Tabela `integration` (`api/src/main/resources/db/migration/V13__integracoes.sql`):

| Coluna | Tipo | Nota |
|---|---|---|
| `id` | BIGINT identity | PK |
| `owner_id` | BIGINT | FK `app_user(id)` com `ON DELETE CASCADE` (excluir a conta apaga as conexões) |
| `type` | TEXT | `NOTION`, `TRELLO` ou `SLACK` |
| `access_token_enc` | TEXT | base64(IV de 12 bytes + texto cifrado + tag) |
| `account_name` | TEXT | workspace do Notion, nome no Trello, equipe do Slack |
| `created_at` | TIMESTAMPTZ | vira `connectedAt` |

`UNIQUE (owner_id, type)`: uma conexão por pessoa e serviço; reconectar troca o token (`replaceToken`). Toda consulta filtra pelo dono. Não se guarda refresh token nem o destino escolhido: o destino vem em cada `POST .../export`.

## A interface `TaskExporter`

```java
public interface TaskExporter {
    enum Content { TAREFAS, RESUMO }
    record Connection(String accessToken, String account) {}
    record Target(String id, String name, String detail) {}
    record TaskItem(String text, String owner, LocalDate due) {}
    record Payload(Content content, String meetingTitle, String meetingUrl, String summaryMd,
                   List<String> decisions, List<TaskItem> tasks) {}
    record Result(int created, String url) {}

    IntegrationType type();
    boolean available();                       // variáveis de ambiente presentes
    String authorizationUrl(String state, String callbackUrl, String appReturnUrl);
    Connection connect(String credential, String callbackUrl);   // code (OAuth) ou token direto (Trello)
    List<Target> targets(String accessToken);
    Result export(String accessToken, String targetId, Payload payload);
}
```

### Como adicionar um fornecedor

1. Acrescentar o valor em `IntegrationType` (`path` usado nas rotas e `label` mostrado em mensagens). A coluna `type` é TEXT, então não precisa de migração.
2. Criar `provider/XxxExporter` como `@Component` implementando `TaskExporter`; ler as credenciais com `@Value("${ouvira.integrations.xxx....:}")` e declarar as chaves em `application.yml`. Usar `ProviderCalls.withTimeout` no `RestClient` e embrulhar cada chamada em `ProviderCalls.run("Xxx", ...)` para herdar a tradução de erros.
3. Falhas específicas do serviço viram `IntegrationProviderException` com o `Kind` certo (`AUTH` pede reconectar).
4. Documentar as variáveis no `api/README.md` e adicionar o serviço na tela do web (`web/lib/types.ts` `IntegrationId`, `IntegracoesView`, `ExportModal`).
5. Testes: um `XxxExporterTest` com servidor simulado (copiar o de `NotionExporterTest`).
6. Se o serviço devolver o token direto no navegador como o Trello, reaproveitar `POST /api/integrations/{tipo}/token`; hoje `IntegrationService.connectWithToken` aceita só `TRELLO` e precisaria de um ajuste.

## O que cada serviço faz

| | Notion | Trello | Slack |
|---|---|---|---|
| Autorização | OAuth, `https://api.notion.com/v1/oauth/authorize`, `owner=user` | `https://trello.com/1/authorize`, `scope=read,write`, `expiration=never` | OAuth v2, `https://slack.com/oauth/v2/authorize` |
| Escopos | capacidades da integração pública (ler e inserir conteúdo; configuradas no painel do Notion) | `read,write` | `chat:write`, `chat:write.public`, `channels:read` |
| Troca de credencial | `POST /v1/oauth/token` com Basic (id:secret) | valida com `GET /1/members/me` | `POST /api/oauth.v2.access` |
| Destinos (`targets`) | databases (`POST /v1/search`, até 100) | listas abertas de quadros abertos (`detail` = quadro) | canais públicos não arquivados (`conversations.list`, até 5 páginas de 200) |
| Tarefas | uma página por tarefa (responsável, prazo e link nos blocos), até 50 | um card por tarefa (`due` ao meio-dia UTC), até 50 | uma mensagem com a lista (corte em 3.500 caracteres) |
| Resumo | uma página (até 100 blocos, 2.000 caracteres por texto) | um card (descrição até 16.000) | uma mensagem |
| Cabeçalhos | `Notion-Version: 2022-06-28`, `Authorization: Bearer` | `Authorization: OAuth oauth_consumer_key="...", oauth_token="..."` | `Authorization: Bearer` |
| Variáveis | `NOTION_CLIENT_ID`, `NOTION_CLIENT_SECRET` | `TRELLO_API_KEY` | `SLACK_CLIENT_ID`, `SLACK_CLIENT_SECRET` |
| Free tier | integração pública é grátis; só vê o que a pessoa compartilhar | Power-Up e API grátis; vale o plano grátis do Trello do usuário | app grátis; o workspace do usuário precisa permitir a instalação |

## Segurança

- **Cifra em repouso:** `TokenCipher` usa `AES/GCM/NoPadding`, chave de 32 bytes em base64 (`INTEGRATIONS_ENC_KEY`), IV aleatório de 12 bytes por token, tag de 128 bits. O contexto autenticado (AAD) é `"{userId}:{TIPO}"`: um token copiado para a linha de outro usuário ou serviço não decifra.
- **Sem chave válida** (vazia, não base64 ou diferente de 32 bytes) a API sobe, o `TokenCipher` fica desligado e todas as integrações aparecem como indisponíveis (`503`). Nada é gravado em texto puro.
- **Rotação da chave:** não existe suporte a duas chaves. Trocar `INTEGRATIONS_ENC_KEY` invalida os tokens guardados: `decrypt` falha, a API responde `409 INTEGRATION_RECONNECT` e a pessoa conecta de novo. Para rotacionar sem derrubar ninguém seria preciso um script que decifre com a chave antiga e regrave com a nova (não existe). Guarde a chave junto dos outros segredos da VM.
- **State do OAuth:** `OAuthStateService` assina `userId.TIPO.expiração.nonce` com HMAC-SHA256 derivado do `JWT_SECRET` (prefixo `oauth-state:`), vale 10 minutos e é comparado em tempo constante. O callback também exige que o tipo do state seja o da URL. Ele não é de uso único: dentro dos 10 minutos o mesmo state pode ser repetido (ver lacunas).
- **Callback público:** é o único endpoint sem JWT; o usuário vem só do state. Respostas com `Cache-Control: no-store`; o front recebe apenas `status` na URL, nunca token.
- **Revogar:** `DELETE /api/integrations/{tipo}` apaga o token do Ouvira. Isso **não** revoga no serviço: para cortar de vez o acesso, a pessoa remove o app nas configurações do Notion, Trello ou Slack. Excluir a conta apaga as linhas por `ON DELETE CASCADE`.
- **Isolamento:** `findByOwnerId...` em todas as leituras; a reunião é buscada com `findByIdAndOwnerId`, então só a dona exporta (membros de equipe não).
- **Logs:** erros HTTP registram só o status; não vazam corpo nem token (`ProviderCalls.run`).
- **LGPD:** o conteúdo enviado é o que a pessoa escolheu enviar, para uma conta dela. Convém avisar na tela que o Ouvira não controla o dado depois do envio.

## Erros e limites

- Tradução central em `ProviderCalls.run`: 401 e 403 viram `AUTH` (reconectar), 404 vira `BAD_TARGET`, 429 vira `RATE_LIMIT`, o resto e falhas de rede viram `FAILED` (`502`). O Slack responde `200` com `ok:false`, então o `SlackExporter.check` traduz `invalid_auth`, `token_revoked`, `token_expired`, `account_inactive`, `not_authed` e `missing_scope` para `AUTH`, `channel_not_found`, `not_in_channel` e `is_archived` para `BAD_TARGET` e `ratelimited` para `RATE_LIMIT`.
- Não há retentativa nem leitura de `Retry-After`: o `429` vai direto ao usuário, que tenta de novo. O limite de tarefas por envio (50) evita estourar os limites dos serviços (Notion: cerca de 3 requisições por segundo; Trello: 300 por 10 s por chave e 100 por 10 s por token; Slack: cerca de 1 mensagem por segundo por canal). Esses números vêm da documentação pública dos serviços e podem mudar; não foram medidos.
- Envio parcial: nas tarefas, cada página ou card é criado em sequência; se o 20º falhar, os 19 anteriores ficam criados e o erro volta sem a contagem. Não há desfazer.
- Reenviar a mesma reunião cria duplicatas, então a API pede confirmação: cada envio que deu certo fica em `meeting_export` (V20); um envio igual (mesmo serviço, conteúdo e destino) sem `reenviar: true` volta `409 EXPORT_ALREADY_SENT` sem chamar o serviço. `GET /api/meetings/{id}/exports` lista os 20 mais novos (só a dona), para a tela avisar "já enviado" e mandar "Enviar de novo" com `reenviar`. Se a consulta ao histórico falhar, o envio segue.

## Criar os apps (passo a passo)

O roteiro completo (Notion integração pública, Power-Up do Trello com origens permitidas, app do Slack com os três escopos e distribuição pública) está em **`api/README.md`, seção "Integrações: enviar tarefas e resumo (Notion, Trello, Slack) > Criar os apps"**. Resumo do que precisa ficar igual:

- O callback do Notion e do Slack é `PUBLIC_API_URL` + `/api/integrations/{tipo}/callback` e precisa ser `https` em produção (em dev local, use um túnel).
- O Trello devolve o token em `APP_URL/app/integracoes?tipo=trello`; a origem do front precisa estar em *Allowed origins* do Power-Up.
- Gere antes `INTEGRATIONS_ENC_KEY` (`openssl rand -base64 32`) e guarde: se mudar, todos reconectam.
- Defina as variáveis só no `.env` da VM ou nos secrets do GitHub; nunca no repositório.

## Webhooks de saída

O Ouvira avisa um endereço da pessoa quando algo acontece. Serve para Zapier, Make, n8n ou um servidor próprio.

**Eventos:** `meeting.ready` (resumo, decisões, perguntas em aberto e tarefas, sem transcrição e sem áudio), `meeting.failed` (com o `errorCode`), `tasks.created` (só quando a IA achou tarefas) e `webhook.test` (botão "Testar").

**Rotas** (`WebhookController`, JWT): `GET/POST /api/webhooks`, `PATCH/DELETE /api/webhooks/{id}` (`active: true` reativa e zera as falhas), `POST /api/webhooks/{id}/test` (enfileira e devolve a entrega, 202) `GET /api/webhooks/{id}/deliveries` (as 50 últimas) e `POST /api/webhooks/{id}/deliveries/{deliveryId}/retry` (reenvia uma entrega `FAILED`: cria uma entrega nova na fila com o mesmo evento e o mesmo corpo, inclusive o `id` do evento, e devolve 202; endpoint inativo ou entrega que não falhou dá 409). Até 5 webhooks por pessoa. O segredo (`whsec_...`) aparece só na resposta da criação.

**Peças:** `WebhookService` (cadastro e publicação do evento: grava uma linha em `webhook_delivery` por endpoint inscrito), `WebhookDeliveryService` (envio), `WebhookWorker` (`@Scheduled`, a cada 5 s, e limpeza diária do registro com mais de 30 dias), `provider/UrlGuard` e `provider/SafeWebhookSender` (SSRF), `WebhookSigner` (assinatura). A publicação é chamada em `MeetingPipeline.finish` (pronta e tarefas) e em `JobWorker` (falha definitiva) e nunca derruba o job.

**Fila:** a mesma ideia da tabela `job`, em tabela própria (`webhook_delivery`): `SELECT ... FOR UPDATE SKIP LOCKED` numa transação curta marca `PROCESSING`, o POST roda fora da transação e o resultado volta em outra. Tabela própria porque o `JobWorker` roda o pipeline de áudio para qualquer linha de `job`, e uma entrega lenta não pode ficar atrás de uma transcrição (o agendador tem 2 threads: `spring.task.scheduling.pool.size`). Entrega presa em `PROCESSING` por mais de 10 min volta para a fila.

**Assinatura:** cabeçalho `Ouvira-Signature: t=<unix>,v1=<hex>`, onde `hex` é HMAC-SHA256 de `"<t>.<corpo>"` com o segredo do endpoint. Também vão `Ouvira-Event` e `Ouvira-Delivery` (UUID da entrega, #235). Quem recebe confere o hash em tempo constante e rejeita `t` com mais de poucos minutos (replay). O segredo fica cifrado no banco (`TokenCipher`, mesma `INTEGRATIONS_ENC_KEY`; sem a chave, criar webhook devolve 503).

**Tentativas:** sucesso é qualquer 2xx. Falha (outro código, timeout, erro de conexão) reagenda com espera de 1 min, 5 min, 30 min e 2 h; na 5ª falha a entrega fica `FAILED`. Um 3xx conta como falha (não seguimos redirecionamento). Cada falha soma em `failure_count` do endpoint e um sucesso zera; a 15ª falha seguida (`ouvira.webhooks.disable-after-failures`) desativa o endpoint com o motivo, e a pessoa reativa na tela. Entregas pendentes de um endpoint desativado ou apagado viram `FAILED` sem envio.

**SSRF:** só `https`, sem usuário na URL. No cadastro e a cada tentativa o nome é resolvido por nós e **todos** os endereços precisam ser públicos (bloqueados: loopback, `0.0.0.0`, privados, CGNAT, link-local e metadados de nuvem `169.254.x`, multicast, reservados, ULA e link-local IPv6, e IPv4 embutido em IPv6). Se um só for interno, recusa (cobre DNS com resposta mista). A conexão vai para o IP validado, não para o nome, então trocar o DNS depois da checagem não ajuda; o certificado é conferido contra o nome (`SafeWebhookSender` abre o socket TLS à mão por isso, o `HttpClient` do Java não deixa fixar o IP). Sem redirecionamento, timeout de conexão de 5 s e de leitura de 10 s, corpo da resposta nunca é lido. Destino interno na entrega falha de vez, sem nova tentativa.

**Modelo (V17):** `webhook_endpoint(id, owner_id, url, secret_enc, events, active, failure_count, disabled_reason, created_at)` e `webhook_delivery(id, endpoint_id, event, payload_json, status, attempts, next_try_at, locked_at, last_status_code, last_error, created_at, delivered_at)`.

**Fica para depois:** app oficial no Zapier (REST hooks e OAuth), eventos de outras coisas além de reunião e tarefa, botão de reenviar na tela, rotação do segredo.

## Servidor MCP (Claude e ChatGPT)

O Ouvira é um servidor MCP remoto em `POST /mcp` (transporte **Streamable HTTP**, sem sessão e sem SSE: cada POST traz uma mensagem JSON-RPC 2.0 e a resposta volta como `application/json`; notificações voltam 202; `GET` e `DELETE` voltam 405, que o transporte permite). Versões do protocolo aceitas: 2025-06-18, 2025-03-26 e 2024-11-05.

**Sem o SDK oficial:** implementamos à mão o subconjunto de ferramentas (`initialize`, `notifications/*`, `ping`, `tools/list`, `tools/call`, lote de mensagens) em `McpServer`. O SDK Java traria um transporte de servlet próprio, mais dependências e outra camada de segurança para quatro métodos. Os testes cobrem o formato das respostas e dos erros (-32700, -32600, -32601, -32602, -32603).

**Autenticação:** token pessoal (`ouv_...`, 256 bits aleatórios) no cabeçalho `Authorization: Bearer`. Criar e revogar na tela Integrações (`GET /api/mcp`, `POST /api/mcp/tokens`, `DELETE /api/mcp/tokens/{id}`, JWT). O token aparece uma vez; no banco fica só o SHA-256 (`mcp_token`, V17) e o prefixo para a pessoa reconhecer. Até 10 ativos por pessoa; último uso atualizado no máximo a cada 5 min. A rota `/mcp` fica fora do JWT do app (`SecurityConfig`) e a checagem é do `McpController`; sem token válido, 401 com `WWW-Authenticate: Bearer`. **OAuth 2.1 fica para depois** (o plano de paridade prevê o Ouvira como servidor de autorização, que também destrava o Zapier): sem ele, os conectores que só sabem fazer o fluxo OAuth precisam de um cabeçalho ou "chave de acesso" manual; confirmar na versão atual de cada serviço.

**Ferramentas** (todas só leitura, `readOnlyHint`):

| Ferramenta | O que faz |
|---|---|
| `listar_reunioes` | Filtros `busca` (título), `status`, `desde`, `ate` (AAAA-MM-DD), `limite` (até 50). Reuniões da pessoa e as compartilhadas com as equipes dela. |
| `obter_reuniao` | Resumo, decisões, tarefas, tópicos, perguntas em aberto e falantes; `incluir_transcricao` traz a transcrição (cortada em 30 mil caracteres). Usa `MeetingService.get`, que respeita o acesso (404 fora dele). |
| `buscar_transcricao` | Falas que contêm o termo, com reunião, falante e tempo; opcionalmente numa reunião só (checada por `MeetingAccess.readable`). |
| `perguntar` | `AskService.ask` com fontes. Gasta a cota gratuita da Groq, então o limite por token vale; cota esgotada vira erro de ferramenta, não de protocolo. |
| `listar_tarefas` | Filtros `concluidas` e `reuniao_id`. Sem `reuniao_id`, só as tarefas das reuniões da própria pessoa. |

**Ids:** `reuniao_id` é o UUID que `listar_reunioes` devolve (#161); número ou texto que não é UUID vira erro de parâmetro, e UUID desconhecido vira "Reunião não encontrada.".

**Acesso:** a regra é a do `MeetingAccess` (dona e equipes com quem a reunião foi compartilhada). O áudio **nunca** é exposto por nenhuma ferramenta (nem o caminho, nem o prazo). Limite de uso: 60 chamadas por minuto por token (`ouvira.mcp.rate-limit-per-minute`, chave pelo hash do token) e 300 por minuto por IP (`ouvira.mcp.ip-rate-limit-per-minute`, contra chute de token).

**Conectar:** a URL é `PUBLIC_API_URL` + `/mcp` e precisa ser pública em HTTPS (a conexão sai da nuvem da Anthropic ou da OpenAI, não do computador da pessoa). No Claude: Configurações, Conectores, conector personalizado. No ChatGPT: modo desenvolvedor, conector MCP. As telas dos dois mudam; conferir antes de divulgar.

**Limites conhecidos:** `perguntar` busca só nas reuniões da própria pessoa (as compartilhadas ficam fora do índice, como na tela Perguntar); sem `Origin` validado (a autenticação é por token, não por cookie); sem notificação de lista de ferramentas alterada.

## Falta ou não foi testado

- Webhooks e MCP: testados só com mocks e servidor simulado. Nenhuma entrega foi feita para um destino real, e nenhum Claude ou ChatGPT conectou no `/mcp` de verdade; as consultas JPA novas (`searchReadable` em `MeetingRepository` e `SegmentRepository`) e a migração V17 não rodaram contra um Postgres (sem Docker neste ambiente), só passam na compilação. Rodar os testes `*IT` (`OUVIRA_IT=true`) antes de publicar.
- Nenhum app OAuth foi criado e nenhum envio foi feito contra Notion, Trello ou Slack reais; formatos de bloco do Notion, `due` do Trello e `chat.postMessage` do Slack só passaram por servidor simulado.
- Distribuição pública do app do Slack e revisão do Notion para integração pública (campos de privacidade e termos): conferir as exigências atuais antes do lançamento.
- Sem rotação de chave de cifragem, sem renovação de token (o Slack só expira se o app ligar rotação de tokens, e o código não trata `refresh_token`), sem state de uso único, sem marca de "já enviado" e sem retentativa.
- Convidados e membros de equipe não exportam (só a dona da reunião).
- Pós-conexão: o web não deixa escolher um destino padrão; a pessoa escolhe a cada envio.
- A página de retorno `/app/integracoes` foi testada só no demo e em testes de contrato com o front, não com um redirecionamento real.

## Agenda e robô de reunião (Ouvira Notetaker)

Como o read.ai: a pessoa conecta o Google Calendar ou o Outlook, e para cada reunião com link do Meet ou do Teams o robô "Ouvira Notetaker" entra no horário, grava, sai no fim e manda o áudio para o pipeline normal (transcrição, falantes, resumo). Zoom é um stub (`ZoomBot`): entrar como convidado exige token OBF e revisão de app.

### Peças

- **API** (V18, `V18__agenda_e_robo.sql`): `calendar_connection` (tokens cifrados com `INTEGRATIONS_ENC_KEY`), `calendar_event`, `bot_session` e `bot_settings`. `bot_session` é também a fila do `BOT_JOIN`: `lockNextDue` usa `FOR UPDATE SKIP LOCKED`.
- **Provedores de agenda** (`CalendarProvider`): `GoogleCalendarProvider` (escopo `calendar.events.readonly`, `syncToken`, `events.watch`), `OutlookCalendarProvider` (Graph, delta, subscriptions) e `DemoCalendarProvider`. Sem push válido, `AgendaScheduler` faz polling a cada 60 s.
- **`AutoJoinPolicy`**: a escolha no evento vence a regra da pessoa (todas, organizo, externos, nenhuma); Zoom nunca entra.
- **`BotService`**: agenda a sessão cerca de 1 min antes, deduplica por `meeting_key` (ex. `MEET:abc-defg-hij`, janela de 30 min: a primeira sessão é a anfitriã, as outras seguem e recebem a reunião pelas equipes em comum), limita robôs simultâneos (`BOT_MAX_CONCURRENT`, padrão 2) e, sem vaga por 3 min, marca `LIMITE` com aviso em PT-BR.
- **`bot/`** (Java 21, Playwright + Chromium, ARM64): `BotRunner` roda uma sessão por thread; `SessionMachine` (pura, testada) decide entrar, esperar, gravar e sair; `GoogleMeetBot` e `TeamsBot` têm uma classe `Sel` de seletores cada; `AudioRecorder` usa um sink PulseAudio por sessão e ffmpeg (Opus/Ogg mono 16 kHz). O bot não acessa o banco: fala com `/api/internal/bot/*` com `X-Bot-Token`.
- **Web**: `/app/agenda` (conectar, regra, "Ouvira entra", "Enviar robô agora", robôs recentes). A lista de reuniões mostra a origem "Robô · Google Meet".

### Sequência

```mermaid
sequenceDiagram
  participant U as Pessoa
  participant W as Web (/app/agenda)
  participant A as API
  participant C as Google/Outlook
  participant B as Bot (Playwright)
  participant P as Pipeline
  U->>W: Conectar agenda
  W->>A: GET /api/calendar/{tipo}/connect
  A-->>U: redireciona ao consentimento
  C-->>A: callback (código) -> tokens cifrados
  C-->>A: push ou polling (syncToken/delta)
  A->>A: evento com link -> AutoJoinPolicy -> bot_session AGENDADO
  B->>A: claim (SKIP LOCKED, limite de robôs)
  B->>C: entra como convidado (Meet/Teams), espera admissão (até 10 min)
  B->>A: status ENTRANDO / SALA_DE_ESPERA / GRAVANDO
  B->>B: grava (PulseAudio + ffmpeg), avisa no chat
  B->>A: audio (UploadService.uploadFromBot)
  A->>P: Meeting source=bot_meet/bot_teams -> transcrição, falantes, resumo
  A-->>W: status PROCESSANDO -> CONCLUIDO
```

O robô sai quando a reunião acaba, quando fica sozinho, ao atingir o tempo máximo (240 min), se for removido, ou se alguém digita exatamente `/sair-ouvira` no chat: então apaga tudo (opt-out). Não admitido em 10 min: `NAO_ADMITIDO`.

### Como validar o robô

Nada disso rodou contra Meet, Teams, Google ou Microsoft reais; os seletores de `GoogleMeetBot.Sel` e `TeamsBot.Sel` são o ponto mais frágil.

Antes de subir tudo, dá para testar só a entrada e a gravação com o **modo de ensaio** (`BOT_TRIAL_URL`), sem API nem agenda: passo a passo em `docs/robo-primeiro-teste.md`.

1. Suba a API com `INTEGRATIONS_ENC_KEY`, `BOT_API_TOKEN` e as credenciais OAuth; suba o `bot` (`COMPOSE_PROFILES=bot`, prefira `API_MEM_LIMIT=5g`).
2. Crie uma reunião de teste no Meet com uma conta sua e mande o robô pela tela Agenda ("Enviar robô agora").
3. Admita o "Ouvira Notetaker" na sala de espera. Confira os chips: entrando, aguardando admissão, gravando.
4. Fale uns 30 s, depois encerre. Confira que chegou uma reunião com origem "Robô · Google Meet", transcrição e falantes.
5. Repita no Teams (o organizador precisa permitir convidados anônimos e dispensar o lobby ou admitir).
6. Teste `/sair-ouvira` no chat (some tudo), não admitir por 10 min (`NAO_ADMITIDO`) e duas reuniões ao mesmo tempo com o mesmo link (uma gravação só).
7. Se um passo falhar, veja os screenshots de falha no volume `bot_debug`, ajuste a classe `Sel` e rode `bot/` com `./mvnw verify`.

## Outras funcionalidades: onde estão descritas

Para não duplicar, a arquitetura do e-mail de recapitulação e do resumo da semana (`MeetingNotifier`, `WeeklyDigestService`), do coach de fala (`SpeechCoach`, `CoachService`), das equipes e do controle de acesso (`TeamService`, `MeetingAccess.requireAudioAccess`, `ScopeController`) e da retenção do áudio (`AudioService`, job diário) está na tabela "Recursos além do pipeline" da seção 4 de `docs/ouvira.md`. Rotas e detalhes finos: `api/README.md` e `docs/api-contrato.md`.
