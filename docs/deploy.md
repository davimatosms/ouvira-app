# Deploy (VPS Hostinger + Cloudflare Pages)

A API (Java 21) e o Postgres com pgvector rodam com `docker compose` na VPS da Hostinger (KVM 2:
2 vCPUs, 8 GB, x86_64, Ubuntu), a mesma que já serve outros sites. O Nginx da própria VPS faz o
HTTPS (certbot) e repassa para a API em `127.0.0.1:8080`. O front (`web/`, export estático do
Next.js) vai para o Cloudflare Pages. O deploy da API é feito pelo GitHub Actions por SSH.

```
GitHub (push na main)
  └─ Actions: build linux/amd64 ─► GHCR (ghcr.io/<dono>/ouvira-api:sha-xxxxxxx)
              └─ SSH (usuário ouvira) ─► /srv/apps/ouvira/scripts/deploy.sh sha-xxxxxxx
                               backup ─► pull ─► sobe a API (Flyway migra) ─► healthcheck ─► (rollback)

VPS Hostinger (Ubuntu, x86_64)                       Cloudflare Pages
  Nginx :80/:443 (certbot) ── outros sites            web/out (NEXT_PUBLIC_API_URL=https://api.ouvira.app)
   └─ api.ouvira.app ─► 127.0.0.1:8080 (api, Spring Boot)
                                       └─ db:5432 (Postgres 16 + pgvector, rede interna)
  cron 03:00 ─► scripts/backup.sh ─► /var/backups/ouvira
```

| Arquivo | Para quê |
|---|---|
| `api/Dockerfile` | Imagem (amd64; também builda arm64): JRE 21, ffmpeg, jars e modelos do sherpa-onnx |
| `infra/docker-compose.prod.yml` | `db` + `api` (+ `caddy` e `bot` opcionais por perfil), volumes, healthchecks, limites de memória |
| `infra/nginx/ouvira-api.conf` | Site do Nginx da VPS: uploads de 500 MB, SSE, Actuator fechado para fora (só `/actuator/health`) |
| `infra/Caddyfile` | Só com `COMPOSE_PROFILES=caddy`, numa máquina sem outro proxy nas portas 80/443 |
| `infra/.env.prod.example` | Modelo do `.env` de produção (sem valores reais) |
| `infra/scripts/deploy.sh` | Deploy com backup antes, healthcheck e rollback automático |
| `infra/scripts/backup.sh` / `restore.sh` | `pg_dump` com rotação (e envio opcional a um bucket) / restauração |
| `.github/workflows/deploy.yml` | Build amd64 → GHCR → deploy por SSH (pula enquanto não houver secrets) |
| `.github/workflows/infra.yml` | Valida tudo sem a VPS: lint, build, e deploy/backup/restore/rollback num runner |

O `infra/docker-compose.yml` continua sendo o de desenvolvimento local.

---

## 1. A VPS

- Hostinger KVM 2, `srv2259766.hstgr.cloud`, IP `189.12.119.127`, Ubuntu, Docker e Nginx já instalados,
  swap de 2 GB já ativo. Outros sites na mesma máquina: `matosstudio.tech` e
  `analytics.matosstudio.tech` (Umami em `127.0.0.1:3100`). Não mexa nas portas 80/443 nem nos sites
  deles: o Ouvira entra só como mais um site do Nginx.
- O firewall da Hostinger (painel → VPS → Firewall) precisa deixar 22, 80 e 443 abertas (já estão).

## 2. Usuário e pastas

```bash
ssh root@189.12.119.127
useradd -m -s /bin/bash -G docker ouvira
install -d -o ouvira -g ouvira -m 750 /srv/apps/ouvira
install -d -o ouvira -g ouvira -m 700 /var/backups/ouvira
```

Chave só para o GitHub Actions:

```bash
# Na sua máquina:
ssh-keygen -t ed25519 -N '' -C 'github-actions-ouvira' -f ouvira_deploy
ssh-copy-id -i ouvira_deploy.pub ouvira@189.12.119.127
ssh-keyscan -H 189.12.119.127     # saída = secret DEPLOY_KNOWN_HOSTS
```

## 3. DNS e HTTPS (Nginx + certbot)

1. DNS do `ouvira.app`: registros **A** `@` (o próprio `ouvira.app`), `www` e `api` → `189.12.119.127`.
   Se o DNS ficar no Cloudflare, deixe os três como *DNS only* (nuvem cinza) para o certbot funcionar.
2. Na VPS, como root:
   ```bash
   sed 's/server_name API_DOMAIN;/server_name api.ouvira.app;/' \
     /srv/apps/ouvira/nginx/ouvira-api.conf > /etc/nginx/sites-available/ouvira-api
   ln -s /etc/nginx/sites-available/ouvira-api /etc/nginx/sites-enabled/
   nginx -t && systemctl reload nginx
   certbot --nginx -d api.ouvira.app --redirect
   ```
   O certbot renova sozinho (timer do systemd). Ao mudar o `ouvira-api.conf` no repositório, aplique
   a mudança à mão em `/etc/nginx/sites-available/ouvira-api` (o certbot acrescentou o bloco 443 lá).

### 3.1 Troca de domínio para ouvira.app (dez/2026)

O domínio único passou a ser `ouvira.app` (site) e `api.ouvira.app` (API). Os endereços antigos
`ouvira.matosstudio.tech` e `ouvira-api.matosstudio.tech` continuam no ar só para redirecionar:

1. DNS conforme o passo 1 acima. Os registros antigos no `matosstudio.tech` ficam como estão.
2. Instale `ouvira-web.conf` com `ouvira.app` e `ouvira-api.conf` com `api.ouvira.app` (passo 2 acima e
   seção 9) e rode `certbot --nginx -d ouvira.app` e `certbot --nginx -d api.ouvira.app`.
3. Instale `infra/nginx/ouvira-redirect.conf` (instruções no topo do arquivo): o site antigo e o
   `www.ouvira.app` respondem 301 para `https://ouvira.app`, e a API antiga responde 308 para
   `https://api.ouvira.app`.
4. Troque no `.env`: `API_DOMAIN`, `APP_URL`, `CORS_ORIGINS`, `MAIL_FROM` e `MAIL_CONTACT`
   (exemplo em `infra/.env.prod.example`), e a variável do repositório `WEB_API_URL`.
5. Atualize fora do repositório: origens e redirect URIs do OAuth (Google, Microsoft, Notion, Slack),
   o hostname no Turnstile e o roteamento de e-mail (seção "Remetente dos e-mails").

## 4. `.env` de produção

Parta de `infra/.env.prod.example`. Duas opções (escolha uma):

- **Na VPS**: copie para `/srv/apps/ouvira/.env`, edite lá e `chmod 600` (dono `ouvira`).
- **No GitHub**: guarde o conteúdo inteiro no secret `PROD_ENV`; cada deploy reescreve
  `/srv/apps/ouvira/.env` com ele. Mudou uma variável? Atualize o secret e rode o workflow de novo.

Gere os segredos com `openssl rand -hex 24` (senha do banco) e `openssl rand -hex 32` (`JWT_SECRET`).
O mínimo para subir: `API_DOMAIN`, `APP_URL`, `CORS_ORIGINS`, `POSTGRES_PASSWORD`, `JWT_SECRET`.
O resto (Groq, SMTP, Google, Turnstile) pode ficar vazio: a API usa os providers falsos e escreve os
e-mails no log. A lista completa de variáveis da API está em `api/README.md`.

**Beta fechado (etapa 10)**: `BETA_INVITE_ONLY=true` deixa entrar pela primeira vez só quem tem
convite (quem já tem conta continua entrando). `BETA_INVITE_DAYS` é a validade do convite (padrão 14).
`ADMIN_EMAIL` recebe os alertas por e-mail (job que falhou de vez e cota diária da Groq acima de
`ALERT_GROQ_DAILY_THRESHOLD`, padrão 0.8); o mesmo alerta sai no máximo uma vez por
`ALERT_DEDUP_WINDOW` (padrão `PT6H`). `ADMIN_EMAILS` (vírgulas; vazio = `ADMIN_EMAIL`) diz quem acessa
`/api/admin/**`. Sem SMTP, convites e alertas vão só para o log.

**Memória**: a VPS tem 8 GB e é dividida com outros sites. Padrões: API 3 GB (heap de 60%),
Postgres 1 GB. O robô de agenda fica desligado; se ligar (`COMPOSE_PROFILES=bot`), use 1 robô com
`BOT_MEM_LIMIT=2g`. O worker processa um job por vez de qualquer forma.

**Perguntar com o modelo real**: a imagem já traz o modelo de embeddings
(paraphrase-multilingual-MiniLM-L12-v2 em ONNX, revisão fixa, sha256 conferido no build) em
`/opt/embeddings`: cerca de 480 MB a mais na imagem. Para ligar, ponha `OUVIRA_EMBEDDING_ENABLED=true` no `.env`
e rode o deploy. Sem a flag, o Perguntar usa o embedder falso (só serve para teste). Com ela:

- **Memória**: o modelo ocupa uns 500 a 600 MB fora do heap, somados ao sherpa da diarização. Com o
  limite padrão da API (3 GB, heap de 60%) sobra pouco para os dois; vale baixar o heap para 50%
  (`JAVA_OPTS=-XX:MaxRAMPercentage=50 -XX:+ExitOnOutOfMemoryError`) ou subir `API_MEM_LIMIT` para `3500m`.
- **Reuniões antigas**: o backfill indexa sozinho, 5 reuniões a cada 5 minutos
  (`OUVIRA_EMBEDDING_BACKFILL_BATCH` e `OUVIRA_EMBEDDING_BACKFILL_DELAY_MS`).
- **Conferir**: no log da API, a criação do bean `OnnxEmbedder` sem erro; no app, uma pergunta sobre
  uma reunião recente responde com citação.

## 6. Secrets e variáveis do GitHub

*Settings → Secrets and variables → Actions*:

| Nome | Tipo | Obrigatório | Valor |
|---|---|---|---|
| `DEPLOY_HOST` | secret | sim | `189.12.119.127` |
| `DEPLOY_USER` | **variável** | sim | `ouvira` (não use secret: o GitHub esconderia "ouvira" no nome da imagem e o build quebra) |
| `DEPLOY_SSH_KEY` | secret | sim | conteúdo da chave **privada** `ouvira_deploy` |
| `DEPLOY_KNOWN_HOSTS` | secret | recomendado | saída do `ssh-keyscan -H <IP>`; sem ele o workflow confia no primeiro acesso |
| `PROD_ENV` | secret | não | `.env` inteiro de produção (ver passo 4) |
| `DEPLOY_PATH` | variável | não | padrão `/srv/apps/ouvira` |
| `DEPLOY_SSH_PORT` | variável | não | padrão `22` |

Enquanto `DEPLOY_HOST`, `DEPLOY_USER` e `DEPLOY_SSH_KEY` não existirem, o workflow **Deploy** só
registra um aviso e termina com sucesso, sem build nem deploy.

A imagem vai para o GHCR com o `GITHUB_TOKEN` (não precisa de secret). Repositório privado tem 500 MB
grátis de pacotes: o workflow apaga as versões antigas e guarda as 5 últimas. A VPS faz login no GHCR
só durante o deploy, com o token do próprio job.

O SSH precisa estar aberto para os IPs do GitHub Actions (eles mudam; ver
`https://api.github.com/meta`, chave `actions`). O mais simples é deixar a 22 aberta só com chave
(confira `PasswordAuthentication no` no `/etc/ssh/sshd_config`).

## 7. Primeiro deploy

1. Confira: DNS resolvendo para a VPS, site do Nginx com HTTPS, `.env` na VPS (ou secret `PROD_ENV`).
2. GitHub → *Actions* → **Deploy** → *Run workflow* (`acao = deploy`). Ou faça um push na `main`
   mexendo em `api/` ou `infra/`.
3. O workflow: build amd64 → publica `ghcr.io/<dono>/ouvira-api:sha-xxxxxxx` e `:latest` → copia
   `docker-compose.prod.yml`, `Caddyfile`, `nginx/` e `scripts/` para `/srv/apps/ouvira` → roda
   `scripts/deploy.sh sha-xxxxxxx`.
4. Teste: `curl https://api.<domínio>/actuator/health` → `{"status":"UP"}`.

O que o `deploy.sh` faz:
1. `docker pull` da tag nova.
2. Sobe o Postgres e espera o healthcheck.
3. Se já existe uma versão rodando, faz um **backup `pre-deploy`** (as migrações do Flyway não têm
   volta automática).
4. Troca a API para a tag nova; o **Flyway aplica as migrações na subida**. Espera o healthcheck
   (`/actuator/health/readiness`: app + Postgres, sem depender do SMTP; até 5 min, falha antes se
   o container reiniciar).
5. Se não ficar saudável, **volta sozinho para a tag anterior** e o workflow falha. Se a versão nova
   já tinha aplicado uma migração incompatível com a anterior, restaure o backup `pre-deploy`.
6. Registra a tag ativa e a anterior em `/srv/apps/ouvira/.deploy.env` e apaga imagens velhas.

### Rollback

- **Para a versão anterior**: *Run workflow* com `acao = rollback`, ou na VPS:
  `cd /srv/apps/ouvira && ./scripts/deploy.sh rollback`.
- **Para uma tag específica** já publicada: `acao = tag`, `tag = sha-xxxxxxx`.
- **Dados**: `./scripts/restore.sh /var/backups/ouvira/ouvira-pre-deploy-<data>.dump`.

### Operação na VPS

```bash
cd /srv/apps/ouvira
alias dc='docker compose -f docker-compose.prod.yml --env-file .env --env-file .deploy.env'
dc ps                     # estado e healthchecks
dc logs -f api            # logs em JSON (rotacionados: 3 x 10 MB por serviço)
dc logs api | grep '"requestId":"<id>"'   # uma requisição (o id vem no header X-Request-Id)
dc logs api | grep '"jobId":"<id>"'       # um job da fila
dc restart api
dc exec db psql -U ouvira ouvira
```

### Deploy sem cortar a reunião do robô

O deploy só recria o robô quando a imagem dele mudou de verdade (mesmas camadas = nada muda no robô;
um deploy só da API não toca nele). Quando mudou, a troca roda em segundo plano (`scripts/bot-update.sh`):
espera não haver sessão do robô ativa nem uma começando nos próximos 5 minutos e só então recria o
contêiner. Acompanhe com `tail -f bot-update.log`. Para aplicar uma mudança do `.env` no robô sem cortar
reunião, rode o mesmo script com a imagem que está no ar:

```bash
img=$(docker inspect -f '{{.Config.Image}}' ouvira-bot-1)
./scripts/bot-update.sh "${img%:*}" "${img##*:}"
```

Se o robô parar mesmo assim (reboot, `dc restart bot`), ele sai da reunião e envia o áudio gravado até
ali; o contêiner tem 90 s para isso (`stop_grace_period`).

### Conta Google do robô (login uma vez, #405)

O Meet não deixa o robô entrar como convidado sem conta, então ele entra numa conta Google só dele
(nome "Ouvira Notetaker"; nunca a conta pessoal). O login fica no volume `bot_google`
(`BOT_GOOGLE_STATE`) e é renovado a cada reunião. A senha nunca passa pelo robô: você digita na tela.

1. Na VPS, abra a tela de login do robô com a **mesma versão** do robô que está no ar. Sem o `BOT_TAG`,
   o `run` usa a cópia `latest` guardada na VPS, que pode ser antiga e não mostra nada. A porta só existe
   no 127.0.0.1 da VPS; use a 5901 porque a 5900 pode estar ocupada por outro serviço:
   ```bash
   cd /srv/apps/ouvira
   export BOT_TAG=$(docker inspect -f '{{.Config.Image}}' ouvira-bot-1 | cut -d: -f2)
   dc --profile bot run --rm -p 127.0.0.1:5901:5900 bot login-google
   ```
   Em uns 10 s o terminal mostra `Senha desta vez: ...` (vale só para esta tela).
2. Na sua máquina, num segundo terminal: `ssh -N -L 5901:127.0.0.1:5901 <usuário>@<IP da VPS>`.
3. Abra `vnc://localhost:5901` (Mac: Finder › Ir › Conectar ao servidor) com a senha do passo 1.
   Entre na conta do robô no navegador que aparece e feche a janela do navegador.
4. O terminal da VPS diz `Login do Google salvo.` Pronto: a próxima reunião já usa a conta.

Quando o login vencer, a sessão termina com "O robô está sem login na conta Google dele" e o log do
robô (`dc logs bot`) pede o `login-google`: repita os passos acima.

### Remetente dos e-mails com o domínio ouvira.app

Os e-mails (lista de espera, código de login, convites, recapitulação) saem de `MAIL_FROM`, e o
rodapé mostra `MAIL_CONTACT`. O padrão do código já é `ouvira.app`: os e-mails saem de
`contato@ouvira.app` (código do beta, convites, login) e o endereço de ajuda, no rodapé dos e-mails, na
landing e no app, é `ajuda@ouvira.app`. Só funciona depois dos passos abaixo.

1. **Domínio** `ouvira.app` comprado (todo `.app` exige HTTPS no navegador; o certbot já cobre isso).
2. **Receber** em `contato@ouvira.app` e `ajuda@ouvira.app`: crie uma caixa ou um encaminhamento grátis para o seu e-mail
   pessoal (por exemplo, o roteamento de e-mail do Cloudflare, se o DNS do domínio ficar lá). Sem isso,
   quem responder ao e-mail recebe erro.
3. **Enviar** pelo mesmo SMTP de hoje (`SMTP_HOST`): no painel do provedor, adicione o domínio
   `ouvira.app` e aprove o remetente `contato@ouvira.app`. O painel mostra os registros de DNS para
   copiar no domínio:
   - **SPF**: um `TXT` em `ouvira.app` com o `include:` que o provedor indicar (um único registro
     `v=spf1 ... ~all`; se já existir, junte os `include:` nele);
   - **DKIM**: o `CNAME` (ou `TXT`) com o seletor que o provedor gerar;
   - **DMARC**: um `TXT` em `_dmarc.ouvira.app` com `v=DMARC1; p=none; rua=mailto:contato@ouvira.app`
     (comece com `p=none`; depois de algumas semanas sem falhas, passe para `p=quarantine`).
4. **Trocar no `.env`** (na VPS ou no secret `PROD_ENV`, ver seção 4) e reiniciar a API:
   ```bash
   MAIL_FROM=Ouvira <contato@ouvira.app>
   MAIL_CONTACT=ajuda@ouvira.app
   ```
   ```bash
   dc up -d api   # recria o contêiner com o .env novo (dc restart não relê o .env)
   ```
5. **Testar**: entre na lista de espera com um e-mail seu. No Gmail, em "Mostrar original", SPF,
   DKIM e DMARC precisam aparecer como `PASS`. Se cair no spam, confira os três registros.

### Beta fechado: convites e feedback

O admin entra no app com um e-mail de `ADMIN_EMAILS` (login normal, por código ou Google) e usa o
JWT do login (`localStorage` do front, ou a resposta de `/api/auth/email/verify`) nas rotas de admin.
Não há segredo de admin à parte: tirar o e-mail da lista corta o acesso. Contrato completo em
`docs/api-contrato.md` ("Beta fechado" e "Admin").

```bash
API=https://api.exemplo.com.br; TOKEN=<jwt do admin>
# convidar as 10 próximas pessoas confirmadas da lista de espera (não reconvida ninguém)
curl -sS -X POST $API/api/admin/invites -H "Authorization: Bearer $TOKEN" \
     -H 'Content-Type: application/json' -d '{"count":10}'
curl -sS "$API/api/admin/invites?status=PENDING" -H "Authorization: Bearer $TOKEN"
curl -sS -X POST $API/api/admin/invites/<id>/resend -H "Authorization: Bearer $TOKEN"   # código novo
curl -sS -X POST $API/api/admin/invites/<id>/revoke -H "Authorization: Bearer $TOKEN"
curl -sS "$API/api/admin/feedback?limit=50" -H "Authorization: Bearer $TOKEN"
```

## 8. Backup

`scripts/backup.sh` faz `pg_dump` no formato custom (comprimido), confere se o arquivo é um dump
válido, guarda em `BACKUP_DIR` (padrão `/var/backups/ouvira`) e apaga os locais com mais de
`BACKUP_KEEP_DAYS` dias (padrão 7). O áudio não entra: fica em `AUDIO_DIR` (volume próprio, com prazo de retenção), e a retenção é o limite do que se perde.

Agende na VPS (`crontab -e` do usuário de deploy):

```cron
0 3 * * * /srv/apps/ouvira/scripts/backup.sh >> /var/backups/ouvira/backup.log 2>&1
*/5 * * * * /srv/apps/ouvira/scripts/watchdog.sh >> /var/backups/ouvira/watchdog.log 2>&1
```

### Cópia fora da VPS (opcional: bucket com URL de pré-autenticação, ex.: Oracle Object Storage)

O Always Free inclui 20 GB de Object Storage. Sem CLI nem chave de API na VPS, usando uma URL de
pré-autenticação (PAR):

1. **Storage → Buckets → Create bucket** `ouvira-backups` (Standard, privado), na região de casa.
2. No bucket, **Lifecycle Policy Rules → Create rule**: *Delete* objetos com mais de 30 dias (é a
   rotação do lado de lá).
3. **Pre-Authenticated Requests → Create**: alvo *Bucket*, acesso **Permit object writes**, validade
   longa (ex.: 1 ano; anote para renovar). Copie a URL (termina em `/o/`).
4. Coloque a URL em `BACKUP_PAR_URL` no `.env`. O próximo backup envia o arquivo com `curl --upload-file`.

A PAR só permite **escrever**: quem tiver a URL não consegue listar nem baixar os dumps. Para
restaurar, baixe o objeto pelo console (ou crie uma PAR de leitura para aquele objeto) e passe a URL
ou o arquivo para o `restore.sh`.

### Restore

```bash
cd /srv/apps/ouvira
./scripts/restore.sh /var/backups/ouvira/ouvira-diario-20261201T030000Z.dump
./scripts/restore.sh 'https://objectstorage.<região>.oraclecloud.com/p/<par>/n/<ns>/b/ouvira-backups/o/<arquivo>.dump'
```

O script para a API, recria o banco, restaura (`pg_restore --exit-on-error`), sobe a API e espera o
healthcheck. Pede para digitar `restaurar` (ou use `--yes`). **Teste o restore de vez em quando**
(o workflow **Infra** testa a cada mudança na infra).

## 9. Front no Cloudflare Pages

### Fase de teste: front na própria VPS

Enquanto não vai para o Cloudflare Pages, o front fica em `https://ouvira.app`, servido
pelo Nginx da VPS (`infra/nginx/ouvira-web.conf`, certificado do certbot). O workflow
**Deploy web** (`.github/workflows/deploy-web.yml`) roda a cada push em `web/**`: build do export
estático e troca atômica de `/srv/apps/ouvira/web`. Variáveis do repositório usadas no build:
`WEB_API_URL`, `WEB_UMAMI_SRC` e `WEB_UMAMI_WEBSITE_ID` (métricas de uso no Umami da VPS,
`analytics.matosstudio.tech`, sem cookies), e opcionalmente `WEB_GOOGLE_CLIENT_ID` e
`WEB_TURNSTILE_SITE_KEY`. Na API: `APP_URL=https://ouvira.app` e o mesmo domínio em
`CORS_ORIGINS`.

**Turnstile na lista de espera (#157):** com `WEB_TURNSTILE_SITE_KEY` no build, o formulário da landing
carrega a verificação no primeiro foco do campo, quase sempre invisível, e manda o token junto. A API só
passa a exigir o token com `WAITLIST_CAPTCHA=true` (padrão `false`), que só deve ser ligado com o
`TURNSTILE_SECRET` configurado e a chave do site no build, para não travar os cadastros.

**Login sem SMTP (só na fase de teste):** com `SMTP_HOST` vazio a API escreve o código de login no
log. Peça o código na tela de entrar e rode `ssh root@189.12.119.127 /srv/apps/ouvira/scripts/codigo-login.sh <e-mail>`:
ele mostra o último código dos últimos 15 min daquele e-mail.

Métricas de funcionamento (contas, reuniões por status, falhas por código, tempos, fila, Groq,
feedback): `/app/admin/` no front, para os e-mails de `ADMIN_EMAILS`.


1. Cloudflare → *Workers & Pages* → *Create* → *Pages* → *Connect to Git* → este repositório.
2. Build:
   - Production branch: `main`
   - Root directory: `web`
   - Build command: `npm ci && npm run build`
   - Build output directory: `out`
   - Variável `NODE_VERSION`: `22`
3. Variáveis de ambiente (*Settings → Variables and Secrets*, em *Production*; são lidas no build,
   então mudar exige um novo deploy do Pages):

   | Variável | Valor |
   |---|---|
   | `NEXT_PUBLIC_API_URL` | `https://api.<domínio>` (sem barra no fim). **Vazia = modo demo** com dados falsos |
   | `NEXT_PUBLIC_GOOGLE_CLIENT_ID` | client id OAuth Web do Google (o mesmo `GOOGLE_CLIENT_ID` da API) |
   | `NEXT_PUBLIC_TURNSTILE_SITE_KEY` | site key do Turnstile (o par da `TURNSTILE_SECRET` da API) |

   Nos *Preview* deployments, deixar `NEXT_PUBLIC_API_URL` vazia mantém os previews em modo demo.
4. Domínio: *Custom domains* → `<domínio>` (e `www`, se quiser).

### CORS na API

A API só aceita chamadas do navegador vindas das origens em `CORS_ORIGINS` (vírgula separando). A
lista aceita padrões com `*` (usa `allowedOriginPatterns` do Spring), o que cobre os previews do Pages:

```
CORS_ORIGINS=https://<domínio>,https://www.<domínio>,https://<projeto>.pages.dev,https://*.<projeto>.pages.dev
```

- Inclua `chrome-extension://<id>` quando a extensão (v0.2) for publicada.
- `APP_URL` deve ser a URL pública do front (vai nos links dos e-mails).
- No Google Cloud, adicione as mesmas origens do front em *Authorized JavaScript origins*; no
  Turnstile, os mesmos domínios.
- Métodos liberados: GET, POST, PATCH, DELETE, OPTIONS; cabeçalhos: `Authorization`, `Content-Type`,
  `X-Request-Id` (o token vai no `Authorization`, sem cookies). `X-Request-Id` também vem exposto na
  resposta, para o front mostrar ou mandar no suporte.

## 10. O que só dá para validar na VPS

O workflow **Infra** sobe a stack de produção num runner x86 (deploy, HTTPS do Caddy com certificado
interno, CORS, Flyway, backup, restore, deploy quebrado com rollback automático e rollback manual) e
faz o build arm64 com QEMU, conferindo ffmpeg e os arquivos do sherpa. Falta conferir na VPS:

- Diarização real com o nativo `linux-x64` do sherpa-onnx: tempo e memória por hora de áudio.
- Limites de memória sob carga (upload de 500 MB + job rodando) sem apertar os outros sites da VPS.
- Deploy por SSH a partir do GitHub Actions e pull do GHCR na VPS.
- Cron do backup e reinício automático após reboot da VPS (`restart: unless-stopped` + Docker no boot).
- E-mails de convite e de alerta saindo de verdade pelo SMTP.
