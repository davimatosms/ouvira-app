# Deploy (VM Oracle Always Free + Cloudflare Pages)

Tudo aqui cabe no free tier. A API (Java 21), o Postgres com pgvector e o Caddy rodam numa VM ARM do
Oracle Always Free com `docker compose`; o front (`web/`, export estático do Next.js) vai para o
Cloudflare Pages. O deploy da API é feito pelo GitHub Actions por SSH.

```
GitHub (push na main)
  └─ Actions: build linux/arm64 ─► GHCR (ghcr.io/<dono>/ouvira-api:sha-xxxxxxx)
              └─ SSH na VM ─► /opt/ouvira/scripts/deploy.sh sha-xxxxxxx
                               backup ─► pull ─► sobe a API (Flyway migra) ─► healthcheck ─► (rollback)

VM Oracle (Ubuntu, ARM)                    Cloudflare Pages
  Caddy :80/:443 (HTTPS automático)          web/out (NEXT_PUBLIC_API_URL=https://api.<domínio>)
   └─ api:8080 (Spring Boot)
       └─ db:5432 (Postgres 16 + pgvector)
  cron 03:00 ─► scripts/backup.sh ─► /var/backups/ouvira (+ Object Storage, opcional)
```

| Arquivo | Para quê |
|---|---|
| `api/Dockerfile` | Imagem multi-arch (arm64/amd64): JRE 21, ffmpeg, jars e modelos do sherpa-onnx |
| `infra/docker-compose.prod.yml` | `db` + `api` + `caddy`, volumes, healthchecks, limites de memória |
| `infra/Caddyfile` | HTTPS automático, uploads de 500 MB, SSE, Actuator fechado para fora (só `/actuator/health`) |
| `infra/.env.prod.example` | Modelo do `.env` de produção (sem valores reais) |
| `infra/scripts/deploy.sh` | Deploy com backup antes, healthcheck e rollback automático |
| `infra/scripts/backup.sh` / `restore.sh` | `pg_dump` com rotação e envio opcional ao Object Storage / restauração |
| `.github/workflows/deploy.yml` | Build arm64 → GHCR → deploy por SSH (pula enquanto não houver secrets) |
| `.github/workflows/infra.yml` | Valida tudo sem a VM: lint, build arm64, e deploy/backup/restore/rollback num runner |

O `infra/docker-compose.yml` continua sendo o de desenvolvimento local.

---

## 1. Criar a VM

1. Conta no [Oracle Cloud](https://cloud.oracle.com) (pede cartão só para verificação; nada é cobrado
   se você ficar nos recursos "Always Free"). Escolha a **região de casa** com cuidado: o Always Free
   só vale nela. `sa-saopaulo-1` ou `sa-vinhedo-1` dão latência menor no Brasil.
2. **Compute → Instances → Create instance**:
   - Image: **Canonical Ubuntu 24.04** (aarch64).
   - Shape: **VM.Standard.A1.Flex** (Ampere, "Always Free-eligible"). Use o máximo grátis da conta:
     hoje 2 OCPUs e 12 GB (a Oracle reduziu de 4/24 em jun/2026; se a sua conta ainda tiver 4/24,
     use e ajuste os limites no `.env`, ver passo 5).
   - Boot volume: até 200 GB no total são grátis; 100 GB sobra.
   - Networking: VCN nova com sub-rede **pública** e "Assign a public IPv4 address".
   - SSH keys: cole a sua chave pública pessoal (para você entrar).
   - Se aparecer "Out of capacity", tente outro Availability Domain ou mais tarde.
3. Reserve o IP: **Networking → IP Management → Reserved Public IPs** e troque o IP efêmero da VNIC
   pelo reservado (também é grátis). Assim o DNS não quebra se a VM for recriada.

## 2. Abrir as portas

São duas camadas:

1. **Security List** da sub-rede (Networking → VCN → Security Lists → Default): adicione regras de
   *ingress* `0.0.0.0/0` TCP **80** e TCP **443** (e UDP **443** para HTTP/3, opcional). A 22 já vem
   aberta; se puder, restrinja ao seu IP (mas o GitHub Actions precisa entrar: ver passo 6).
2. **Firewall do Ubuntu**: a imagem da Oracle vem com regras de `iptables` que rejeitam tudo além da
   22. O Docker publica as portas pela cadeia `FORWARD` (que ele mesmo libera), mas abra também na
   `INPUT` para não ter surpresa:
   ```bash
   sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 80 -j ACCEPT
   sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 443 -j ACCEPT
   sudo iptables -I INPUT 6 -m state --state NEW -p udp --dport 443 -j ACCEPT
   sudo netfilter-persistent save
   ```

## 3. Preparar a VM

```bash
ssh ubuntu@<IP>
sudo apt-get update && sudo apt-get -y upgrade
# Docker Engine + plugin compose (repositório oficial, arm64)
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu          # saia e entre de novo no SSH
# Pastas do Ouvira e dos backups
sudo install -d -o ubuntu -g ubuntu -m 755 /opt/ouvira
sudo install -d -o ubuntu -g ubuntu -m 700 /var/backups/ouvira
# Swap de 2 GB (folga para picos do build de índice / JVM)
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile \
  && sudo swapon /swapfile && echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
# Atualizações de segurança automáticas
sudo apt-get install -y unattended-upgrades
```

**Usuário de deploy**: pode ser o próprio `ubuntu`, mas o ideal é uma chave só para o GitHub Actions:

```bash
# Na sua máquina:
ssh-keygen -t ed25519 -N '' -C 'github-actions-ouvira' -f ouvira_deploy
ssh-copy-id -i ouvira_deploy.pub ubuntu@<IP>
ssh-keyscan -H <IP>            # saída = secret DEPLOY_KNOWN_HOSTS
```

## 4. DNS

Crie um registro **A** `api.<seu-domínio>` → IP público da VM (o reservado).

- Se o domínio estiver na **Cloudflare**, deixe esse registro como **DNS only (nuvem cinza)**. O proxy
  grátis da Cloudflare limita o corpo da requisição a 100 MB, e o upload aceita até 500 MB. O Caddy
  cuida do HTTPS (Let's Encrypt) sozinho na primeira subida, desde que o DNS já resolva e a porta 80
  esteja aberta.
- Sem domínio próprio, um subdomínio grátis de DNS dinâmico (ex.: DuckDNS) também funciona com o Caddy.

## 5. `.env` de produção

Parta de `infra/.env.prod.example`. Duas opções (escolha uma):

- **Na VM**: `scp infra/.env.prod.example ubuntu@<IP>:/opt/ouvira/.env`, edite lá e `chmod 600`.
- **No GitHub**: guarde o conteúdo inteiro no secret `PROD_ENV`; cada deploy reescreve
  `/opt/ouvira/.env` com ele (bom para não depender da VM). Mudou uma variável? Atualize o secret e
  rode o workflow de novo.

Gere os segredos com `openssl rand -hex 24` (senha do banco) e `openssl rand -hex 32` (`JWT_SECRET`).
O mínimo para subir: `API_DOMAIN`, `ACME_EMAIL`, `APP_URL`, `CORS_ORIGINS`, `POSTGRES_PASSWORD`,
`JWT_SECRET`. O resto (Groq, SMTP, Google, Turnstile) pode ficar vazio: a API usa os providers
falsos e escreve os e-mails no log. A lista completa de variáveis da API está em `api/README.md`.

**Beta fechado (etapa 10)**: `BETA_INVITE_ONLY=true` deixa entrar pela primeira vez só quem tem
convite (quem já tem conta continua entrando). `BETA_INVITE_DAYS` é a validade do convite (padrão 14).
`ADMIN_EMAIL` recebe os alertas por e-mail (job que falhou de vez e cota diária da Groq acima de
`ALERT_GROQ_DAILY_THRESHOLD`, padrão 0.8); o mesmo alerta sai no máximo uma vez por
`ALERT_DEDUP_WINDOW` (padrão `PT6H`). `ADMIN_EMAILS` (vírgulas; vazio = `ADMIN_EMAIL`) diz quem acessa
`/api/admin/**`. Sem SMTP, convites e alertas vão só para o log.

**Memória**: os padrões cabem em 12 GB (API 6 GB com heap de 60%, Postgres 2 GB, Caddy 256 MB, o
resto para o SO e o cache de disco). Numa VM de 24 GB / 4 OCPUs: `API_MEM_LIMIT=12g`, `API_CPUS=3`,
`DB_MEM_LIMIT=4g`, `DB_SHARED_BUFFERS=1GB`, `DB_EFFECTIVE_CACHE_SIZE=3GB`. O worker processa um job
por vez de qualquer forma.

## 6. Secrets e variáveis do GitHub

*Settings → Secrets and variables → Actions*:

| Nome | Tipo | Obrigatório | Valor |
|---|---|---|---|
| `DEPLOY_HOST` | secret | sim | IP público (reservado) ou `api.<domínio>` |
| `DEPLOY_USER` | secret | sim | `ubuntu` (ou o usuário de deploy) |
| `DEPLOY_SSH_KEY` | secret | sim | conteúdo da chave **privada** `ouvira_deploy` |
| `DEPLOY_KNOWN_HOSTS` | secret | recomendado | saída do `ssh-keyscan -H <IP>`; sem ele o workflow confia no primeiro acesso |
| `PROD_ENV` | secret | não | `.env` inteiro de produção (ver passo 5) |
| `DEPLOY_PATH` | variável | não | padrão `/opt/ouvira` |
| `DEPLOY_SSH_PORT` | variável | não | padrão `22` |

Enquanto `DEPLOY_HOST`, `DEPLOY_USER` e `DEPLOY_SSH_KEY` não existirem, o workflow **Deploy** só
registra um aviso e termina com sucesso, sem build nem deploy.

A imagem vai para o GHCR com o `GITHUB_TOKEN` (não precisa de secret). Repositório privado tem 500 MB
grátis de pacotes: o workflow apaga as versões antigas e guarda as 5 últimas. A VM faz login no GHCR
só durante o deploy, com o token do próprio job.

O SSH precisa estar aberto para os IPs do GitHub Actions (eles mudam; ver
`https://api.github.com/meta`, chave `actions`). O mais simples é deixar a 22 aberta só com chave
(senha já vem desativada na imagem da Oracle).

## 7. Primeiro deploy

1. Confira: DNS resolvendo para a VM, portas 80/443 abertas, `.env` na VM (ou secret `PROD_ENV`).
2. GitHub → *Actions* → **Deploy** → *Run workflow* (`acao = deploy`). Ou faça um push na `main`
   mexendo em `api/` ou `infra/`.
3. O workflow: build arm64 → publica `ghcr.io/<dono>/ouvira-api:sha-xxxxxxx` e `:latest` → copia
   `docker-compose.prod.yml`, `Caddyfile` e `scripts/` para `/opt/ouvira` → roda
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
6. Registra a tag ativa e a anterior em `/opt/ouvira/.deploy.env` e apaga imagens velhas.

### Rollback

- **Para a versão anterior**: *Run workflow* com `acao = rollback`, ou na VM:
  `cd /opt/ouvira && ./scripts/deploy.sh rollback`.
- **Para uma tag específica** já publicada: `acao = tag`, `tag = sha-xxxxxxx`.
- **Dados**: `./scripts/restore.sh /var/backups/ouvira/ouvira-pre-deploy-<data>.dump`.

### Operação na VM

```bash
cd /opt/ouvira
alias dc='docker compose -f docker-compose.prod.yml --env-file .env --env-file .deploy.env'
dc ps                     # estado e healthchecks
dc logs -f api            # logs em JSON (rotacionados: 3 x 10 MB por serviço)
dc logs api | grep '"requestId":"<id>"'   # uma requisição (o id vem no header X-Request-Id)
dc logs api | grep '"jobId":"<id>"'       # um job da fila
dc restart api
dc exec db psql -U ouvira ouvira
```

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

Agende na VM (`crontab -e` do usuário de deploy):

```cron
0 3 * * * /opt/ouvira/scripts/backup.sh >> /var/backups/ouvira/backup.log 2>&1
```

### Cópia fora da VM (Oracle Object Storage, Always Free)

O Always Free inclui 20 GB de Object Storage. Sem CLI nem chave de API na VM, usando uma URL de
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
cd /opt/ouvira
./scripts/restore.sh /var/backups/ouvira/ouvira-diario-20261201T030000Z.dump
./scripts/restore.sh 'https://objectstorage.<região>.oraclecloud.com/p/<par>/n/<ns>/b/ouvira-backups/o/<arquivo>.dump'
```

O script para a API, recria o banco, restaura (`pg_restore --exit-on-error`), sobe a API e espera o
healthcheck. Pede para digitar `restaurar` (ou use `--yes`). **Teste o restore de vez em quando**
(o workflow **Infra** testa a cada mudança na infra).

## 9. Front no Cloudflare Pages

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

## 10. O que só dá para validar com a VM

O workflow **Infra** sobe a stack de produção num runner x86 (deploy, HTTPS do Caddy com certificado
interno, CORS, Flyway, backup, restore, deploy quebrado com rollback automático e rollback manual) e
faz o build arm64 com QEMU, conferindo ffmpeg e os arquivos do sherpa. Falta conferir na VM:

- Certificado real do Let's Encrypt (DNS + portas 80/443).
- A imagem arm64 rodando em Ampere de verdade: carga do nativo `linux-aarch64` do sherpa-onnx numa
  diarização real, tempo e memória por hora de áudio (etapa 2 do plano).
- Limites de memória sob carga (upload de 500 MB + job rodando).
- Envio do backup para o Object Storage pela PAR.
- Deploy por SSH a partir do GitHub Actions e pull do GHCR na VM.
- Cron do backup e reinício automático após reboot da VM (`restart: unless-stopped` + Docker no boot).
- E-mails de convite e de alerta saindo de verdade pelo SMTP (Oracle Email Delivery).
