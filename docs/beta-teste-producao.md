# Teste em produção antes do beta

Roteiro para conferir produção com uma conta de admin antes de abrir o beta. Leva uns 15 minutos.

## 1. Conta de admin de teste

No Ouvira não há senha. Admin é quem tem o e-mail em `ADMIN_EMAILS` e entra pelo login normal
(código por e-mail ou Google). Admin entra mesmo sem convite.

**Onde mudar.** O deploy da API (`.github/workflows/deploy.yml`, passo "Escrever .env") reescreve
`/srv/apps/ouvira/.env` inteiro a cada deploy quando o secret `PROD_ENV` existe.

- **Se o repositório usa o secret `PROD_ENV`:** ponha o `ADMIN_EMAILS` lá (Settings > Secrets and
  variables > Actions > `PROD_ENV`), senão o próximo deploy apaga a mudança. Para valer já, faça
  a mesma mudança no `.env` da VPS, como abaixo.
- **Se não usa:** o deploy mantém o `.env` da VPS, e basta editar lá.

Na VPS:

```bash
cd /srv/apps/ouvira
nano .env    # ADMIN_EMAILS=email-de-sempre,email-de-teste (separados por vírgula, sem espaços)
docker compose -f docker-compose.prod.yml --env-file .env --env-file .deploy.env up -d api
```

Se `ADMIN_EMAILS` estiver vazio, vale só o `ADMIN_EMAIL`, então ponha os dois e-mails na lista.
Para tirar o acesso depois, apague o e-mail da lista (no `PROD_ENV` também, se usar) e rode o
mesmo `up -d api`.

## 2. Roteiro

Use uma janela anônima para cada pessoa (admin e convidado).

| # | Onde | Faça | Deve acontecer |
|---|------|------|----------------|
| 1 | Página inicial | Abra o site | Landing carrega, sem erro no console |
| 2 | Lista de espera | Entre com um e-mail seu que **não** é admin | Chega o e-mail de confirmação; o link abre a página "vaga confirmada" |
| 3 | `/entrar` | Entre com o e-mail de admin | Chega o código de 6 dígitos; o login abre o app |
| 4 | `/app/admin/` | Veja a lista de espera e convide o e-mail do passo 2 | O convite aparece como pendente; chega o e-mail com o link `/entrar?convite=...` |
| 5 | Link do convite | Abra na outra janela e entre com o e-mail convidado | A conta é criada; o convite passa a usado |
| 6 | `/entrar` | Tente entrar com um e-mail sem convite | Mensagem de que o acesso é só por convite |
| 7 | App (convidado) | Envie um áudio curto (1 a 2 min) | A reunião entra na fila e termina com transcrição, falantes e resumo |
| 8 | Perguntar | Pergunte algo sobre a reunião | Resposta com citação da reunião |
| 9 | Reunião | Apague a reunião | Ela some da lista, e o Perguntar não cita mais essa reunião |
| 10 | `/app/admin/` | Veja métricas e feedback | Números batem com o que você fez |

Se algum passo falhar, anote o número do passo, a hora e o que apareceu na tela, e abra uma issue
com a etiqueta `p1`.
