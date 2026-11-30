# Ouvira API

Spring Boot 3.5 (Java 21), em camadas MVC: `controller` (HTTP), `service` (regras), `repository` (Spring Data JPA), `model` (entidades), `dto`, `config`, `exception` (erros em PT-BR) e `provider` (interfaces `SpeechToText`, `Diarizer`, `LlmClient`). A "view" é o `web/`; a API só responde JSON.

## Rodar
```bash
docker compose -f infra/docker-compose.yml up db      # Postgres 16 + pgvector
cd api && ./mvnw spring-boot:run                      # perfil local (padrão)
./mvnw verify                                         # testes (não precisam de banco)
```
As migrações Flyway (`src/main/resources/db/migration`) rodam na subida. Stack completa: `docker compose -f infra/docker-compose.yml --env-file infra/.env up --build`.

## Variáveis
| Variável | Local (padrão) | Obs. |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/ouvira` | obrigatória no perfil `prod` |
| `DB_USER` / `DB_PASSWORD` | `ouvira` / `ouvira_dev` | obrigatórias no `prod` |
| `CORS_ORIGINS` | `http://localhost:3000` | origens separadas por vírgula |
| `PUBLIC_API_URL` | `http://localhost:8080` | base do link de confirmação |
| `JWT_SECRET` | valor de dev marcado (só no perfil `local`) | HS256, mínimo 32 caracteres; obrigatória no `prod` |
| `CODE_PEPPER` | vazio (usa `JWT_SECRET`) | pepper do HMAC dos códigos de login |
| `GOOGLE_CLIENT_ID` | vazio | client id OAuth Web do Google; vazio desativa o login Google |
| `TURNSTILE_SECRET` | vazio | vazio aceita qualquer captcha (dev) |
| `SMTP_HOST` / `SMTP_PORT` / `SMTP_USER` / `SMTP_PASSWORD` | vazio / `587` | com host: envio real (Oracle Email Delivery); sem host: o código aparece no log |
| `MAIL_FROM` | `Ouvira <nao-responda@ouvira.app>` | remetente (precisa ser um sender aprovado) |
| `MONTHLY_MINUTES_LIMIT` | `600` | `usage.minutesLimit` de `/api/me` |
| `SPRING_PROFILES_ACTIVE` | `local` | `prod` em produção |

## Endpoints
- `POST /api/waitlist` `{ "email": "...", "source": "opcional" }`: `201 {"status":"ok"}`; `200` se já existe; `400` e-mail inválido; `429` acima de 5 por minuto por IP.
- `GET /api/waitlist/confirm?token=...`: marca `confirmed_at` (`404` se o token não existe).
- Login (ver `docs/api-contrato.md`): `POST /api/auth/google`, `POST /api/auth/email/start`, `POST /api/auth/email/verify`, `POST /api/auth/logout`; conta: `GET|PATCH|DELETE /api/me`. Demais rotas exigem `Authorization: Bearer <jwt>` (HS256, 30 dias; principal `AuthUser(id, email)`).
- Códigos por e-mail: 6 dígitos, validade de 10 min, 5 tentativas, uso único, reenvio após 60 s e no máximo 5 por hora por e-mail (429). Só o HMAC é guardado.
- CORS: `CORS_ORIGINS` aceita várias origens; a extensão do Chrome precisa entrar como `chrome-extension://<id>`.
- `GET /actuator/health`.

Sem `SMTP_HOST`, os e-mails (confirmação e código de login) são só escritos no log.
