# Plano de desenvolvimento

Status em 29/11/2026: design completo (FigCraft) e landing em código (`web/`). Começando o MVP.

Landing (01/12/2026): marca "Fala e escuta" em todas as telas; imagem de compartilhamento (`og.png` 1200x630, `summary_large_image`), ícone maskable 512 e apple-touch-icon 180 ✅. Gerador em `docs/design/compartilhamento/gerador.py`.

## MVP (v0.1)
| # | Etapa | Status |
|---|---|---|
| 1 | Base do backend (`api/`): Spring Boot 3 + Java 21, Postgres + pgvector no docker-compose, schema da seção 5, endpoint da lista de espera ligado à landing | ✅ |
| 2 | Spike de diarização: sherpa-onnx na JVM com áudio PT-BR (risco técnico) | ✅ viável (ver `spikes/diarizacao/RESULTADO.md`). Falta medir na VM ARM e com áudio real |
| 3 | Login: Google (OAuth2) ou código de 6 dígitos por e-mail, sem senha (decisão de 29/11/2026), + JWT e Turnstile | ✅ código e testes. Falta configurar o Google Cloud, o Turnstile e o SMTP |
| 4 | Upload + fila no Postgres (`FOR UPDATE SKIP LOCKED`) + worker (um job por vez) | ✅ código e testes, com providers falsos. Falta validar no Postgres real |
| 5 | Pipeline: ffmpeg → Groq Whisper → diarização → alinhamento → apagar áudio | ✅ código e testes; sherpa rodou de verdade. Falta testar ffmpeg real, Groq com chave e a imagem ARM |
| 6 | Resumo, decisões e tarefas (Groq LLM, map-reduce, JSON validado) | ✅ código e testes (sem chamada real à Groq) |
| 7 | Controle de cota da Groq (hora/dia, previsão na fila, limite por usuário) | ✅ código e testes (livro `groq_usage`, adiamento no worker, previsão, teto diário, reset mensal, e-mail "reunião pronta"); sem chamada real à Groq |
| 8 | App web: telas do MVP em código (front começou em 29/11/2026 com API simulada) + SSE + e-mail "reunião pronta" | ⏳ |
| 9 | Infra: VM Oracle Always Free, Caddy, GitHub Actions, backup, Cloudflare Pages | ⏳ |
| 10 | Beta fechado: convites da lista de espera e áudios de teste PT-BR | ⏳ |

## v0.2
Link compartilhável · extensão do Chrome (código começou em 29/11/2026, em `extension/`) · Perguntar (RAG com citações) · tela de tarefas · modelos de reunião.

**Status em 01/12/2026:** no app web, Perguntar e Compartilhar aparecem com o selo "Em breve" no modo real até a v0.2 (flags em `web/lib/features.ts`, ligadas por `NEXT_PUBLIC_FEATURE_ASK` e `NEXT_PUBLIC_FEATURE_SHARE`). No modo demo continuam funcionando. O front já segue `docs/api-contrato.md` (`expiresInDays` no POST de compartilhamento).

## v0.3+
Gravador desktop · opção de manter áudio · integração com o Arara.

## Ambiente local (29/11/2026)
- Java 21 (Temurin, arm64) instalado. Build com **Maven Wrapper** (`./mvnw`), sem Maven global.
- **Docker não instalado.** O `docker-compose` fica pronto, mas para rodar o Postgres localmente é preciso instalar Docker Desktop ou OrbStack (gratuitos para uso pessoal).
