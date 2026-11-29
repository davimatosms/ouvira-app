# Plano de desenvolvimento

Status em 29/11/2026: design completo (FigCraft) e landing em código (`web/`). Começando o MVP.

## MVP (v0.1)
| # | Etapa | Status |
|---|---|---|
| 1 | Base do backend (`api/`): Spring Boot 3 + Java 21, Postgres + pgvector no docker-compose, schema da seção 5, endpoint da lista de espera ligado à landing | ✅ |
| 2 | Spike de diarização: sherpa-onnx na JVM com áudio PT-BR (risco técnico) | ✅ viável (ver `spikes/diarizacao/RESULTADO.md`). Falta medir na VM ARM e com áudio real |
| 3 | Login com Google (OAuth2 + JWT) | ⏳ |
| 4 | Upload + fila no Postgres (`FOR UPDATE SKIP LOCKED`) + worker (um job por vez) | ⏳ |
| 5 | Pipeline: ffmpeg → Groq Whisper → diarização → alinhamento → apagar áudio | ⏳ |
| 6 | Resumo, decisões e tarefas (Groq LLM, map-reduce, JSON validado) | ⏳ |
| 7 | Controle de cota da Groq (hora/dia, previsão na fila, limite por usuário) | ⏳ |
| 8 | App web: telas do MVP em código + SSE + e-mail "reunião pronta" | ⏳ |
| 9 | Infra: VM Oracle Always Free, Caddy, GitHub Actions, backup, Cloudflare Pages | ⏳ |
| 10 | Beta fechado: convites da lista de espera e áudios de teste PT-BR | ⏳ |

## v0.2
Link compartilhável · extensão do Chrome · Perguntar (RAG com citações) · tela de tarefas · modelos de reunião.

## v0.3+
Gravador desktop · opção de manter áudio · integração com o Arara.

## Ambiente local (29/11/2026)
- Java 21 (Temurin, arm64) instalado. Build com **Maven Wrapper** (`./mvnw`), sem Maven global.
- **Docker não instalado.** O `docker-compose` fica pronto, mas para rodar o Postgres localmente é preciso instalar Docker Desktop ou OrbStack (gratuitos para uso pessoal).
