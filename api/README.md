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
| `SPRING_PROFILES_ACTIVE` | `local` | `prod` em produção |

## Endpoints
- `POST /api/waitlist` `{ "email": "...", "source": "opcional" }`: `201 {"status":"ok"}`; `200` se já existe; `400` e-mail inválido; `429` acima de 5 por minuto por IP.
- `GET /api/waitlist/confirm?token=...`: marca `confirmed_at` (`404` se o token não existe).
- `GET /actuator/health`.

O envio do e-mail de confirmação é simulado (log). TODO: Oracle Email Delivery.
