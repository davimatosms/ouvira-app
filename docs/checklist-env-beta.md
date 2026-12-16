# Checklist do `.env` de produção para o beta

O que conferir ou preencher no `.env` da API na VPS antes de abrir o beta. Nenhum valor aqui é real.
Lista completa e comentada: `infra/.env.prod.example`. Passo a passo do deploy: `docs/deploy.md`.

## Onde fica o `.env`

- **Se existe o secret `PROD_ENV`** (GitHub → Settings → Secrets and variables → Actions): edite **o secret**.
  Cada deploy reescreve `/srv/apps/ouvira/.env` com ele, então uma mudança feita só na VPS se perde no
  próximo deploy.
- **Se não existe**: edite `/srv/apps/ouvira/.env` na VPS (`chmod 600`).

## Obrigatório para o beta

| Variável | Valor | Para que serve | Onde conseguir |
|---|---|---|---|
| `API_DOMAIN` | `ouvira-api.matosstudio.tech` | Endereço público da API (HTTPS e callbacks de login e agenda) | Já definido |
| `APP_URL` | `https://ouvira.matosstudio.tech` | Base dos links dos e-mails | Já definido |
| `CORS_ORIGINS` | `https://ouvira.matosstudio.tech` | Quais sites podem chamar a API | Já definido |
| `POSTGRES_PASSWORD` | segredo | Senha do banco | Já existe. Não troque: o banco já foi criado com ela |
| `JWT_SECRET` | segredo (32+ caracteres) | Assina as sessões de login | Já existe. Trocar desloga todo mundo |
| `GROQ_API_KEY` | `gsk_...` | Transcrição e resumo de verdade. Vazio = texto falso | console.groq.com → API Keys → Create API Key |
| `GOOGLE_CLIENT_ID` | `...apps.googleusercontent.com` | Botão "Entrar com Google" | Já funciona (testado em 14/12) |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD` | dados do provedor | Envia código de login, convites e "reunião pronta". Vazio = e-mail só no log | Painel do provedor de e-mail → SMTP |
| `MAIL_FROM` | `Ouvira <remetente@seu-dominio>` | Remetente dos e-mails | Um remetente já aprovado no provedor |
| `BETA_INVITE_ONLY` | `true` | Só cria conta quem foi convidado da lista de espera | Escolha sua |
| `ADMIN_EMAILS` | seu e-mail de admin | Quem vê `/app/admin` (lista de espera, convites, métricas) | Seu e-mail |
| `ADMIN_EMAIL` | seu e-mail | Recebe alertas (job que falhou, cota da Groq) | Seu e-mail |
| `OUVIRA_EMBEDDING_ENABLED` | `true` | Liga o Perguntar com o modelo real. `false` = respostas de teste | Nada a buscar: o modelo já vem na imagem |
| `JAVA_OPTS` | `-XX:MaxRAMPercentage=50 -XX:+ExitOnOutOfMemoryError` | Deixa memória para o modelo do Perguntar | Copie como está. Só junto com a linha de cima |

### Robô que entra na chamada

Precisa do PR #302 na `main` (ele publica a imagem do robô).

| Variável | Valor | Para que serve | Onde conseguir |
|---|---|---|---|
| `COMPOSE_PROFILES` | `bot` | Liga o serviço do robô no deploy | Copie como está |
| `BOT_API_TOKEN` | segredo | Senha entre a API e o robô (os dois leem do mesmo `.env`) | Rode `openssl rand -hex 32` e cole o resultado |
| `BOT_MAX_CONCURRENT` | `1` | Um robô por vez (a VPS é dividida com outros sites) | Copie como está |
| `BOT_MEM_LIMIT` | `2g` | Memória máxima do robô | Copie como está |
| `BOT_CPUS` | `1.5` | CPU máxima do robô | Copie como está |

O primeiro teste não precisa da agenda: cole o link do Meet em **Agenda** no app.

### Turnstile (anti-robô no login e na lista de espera)

| Variável | Onde vai | Valor | Onde conseguir |
|---|---|---|---|
| `TURNSTILE_SECRET` | `.env` da API | *Secret key* | Cloudflare → Turnstile → Add widget (domínio `ouvira.matosstudio.tech`) |
| `WEB_TURNSTILE_SITE_KEY` | GitHub → Settings → Secrets and variables → Actions → **Variables** | *Site key* do mesmo widget | Mesma tela |
| `WAITLIST_CAPTCHA` | `.env` da API | `true` | **Por último**, depois que o site foi publicado com a site key. Antes disso, trava a lista de espera |

## Opcional

| Variável | Valor | Para que serve | Onde conseguir |
|---|---|---|---|
| `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET` | credencial OAuth | Conectar o Google Agenda (o robô entra sozinho nas reuniões, #143) | Google Cloud Console → APIs e serviços → ativar "Google Calendar API" → Tela de consentimento (externa, escopo `calendar.events.readonly`) → Credenciais → ID do cliente OAuth (Aplicativo da Web) com redirect `https://ouvira-api.matosstudio.tech/api/calendar/google/callback`. Até o Google verificar o app, só 100 usuários de teste |
| `MS_OAUTH_CLIENT_ID`, `MS_OAUTH_CLIENT_SECRET` | credencial OAuth | Conectar o Outlook | portal.azure.com → Microsoft Entra ID → Registros de aplicativo → Novo (contas de qualquer diretório e pessoais), redirect Web `https://ouvira-api.matosstudio.tech/api/calendar/outlook/callback`, permissões delegadas `offline_access Calendars.Read User.Read`, Certificados e segredos → novo segredo |
| `INTEGRATIONS_ENC_KEY` | segredo | Cifra os tokens da agenda e das integrações. **Obrigatória se ligar a agenda** | Rode `openssl rand -base64 32`. Não troque depois: os tokens salvos deixam de abrir |
| `CODE_PEPPER` | segredo | Proteção extra dos códigos de login. Vazio = usa o `JWT_SECRET` | `openssl rand -hex 32` |
| `BETA_GROUP_URL` | link do grupo | O e-mail de convite chama para o grupo do WhatsApp dos testers | WhatsApp → grupo → Convidar via link |
| `MAIL_CONTACT` | e-mail de contato | Contato no rodapé dos e-mails (padrão `contato@matosstudio.tech`) | Seu e-mail de contato |
| `BETA_INVITE_DAYS` | `14` | Validade do convite, em dias | Padrão já serve |
| `STRIPE_*` | vazio | Cobrança. No beta fica desligada | Deixe vazio |

## Como aplicar

**Com o secret `PROD_ENV`:** atualize o secret e rode o deploy: GitHub → Actions → **Deploy** → Run
workflow → `deploy`. O deploy reescreve o `.env` e reinicia a API (e o robô, com `COMPOSE_PROFILES=bot`).

**Editando direto na VPS:**

```bash
cd /srv/apps/ouvira
alias dc='docker compose -f docker-compose.prod.yml --env-file .env --env-file .deploy.env'
dc up -d api        # recria a API com o .env novo (restart não lê o .env de novo)
dc up -d bot        # só com COMPOSE_PROFILES=bot e BOT_API_TOKEN
dc ps               # tudo "healthy"
dc logs --tail 50 api
```

Variáveis `WEB_*` só valem depois de um novo build do site: GitHub → Actions → **Deploy web** → Run workflow.

## Como conferir

- **Groq:** suba um áudio curto no app; a transcrição sai com o que foi falado, não com texto de teste.
- **Perguntar:** no log da API, `OnnxEmbedder` sem erro; no app, uma pergunta sobre uma reunião recente responde com citação.
- **Robô:** `dc ps` mostra `bot` rodando; em **Agenda**, cole o link do Meet e admita o convidado "Ouvira".
- **E-mail:** peça um código de login para o seu e-mail.
- **Turnstile:** a lista de espera da landing continua aceitando e-mails depois do `WAITLIST_CAPTCHA=true`.
