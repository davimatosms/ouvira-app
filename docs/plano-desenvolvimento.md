# Plano de desenvolvimento

Status em 29/11/2026: design completo (FigCraft) e landing em código (`web/`). Começando o MVP.
Atualizado em 01/12/2026: CI no GitHub Actions e backend validado no Postgres real (etapas 4 e 9).

Landing (01/12/2026): marca "Fala e escuta" em todas as telas; imagem de compartilhamento (`og.png` 1200x630, `summary_large_image`), ícone maskable 512 e apple-touch-icon 180 ✅. Gerador em `docs/design/compartilhamento/gerador.py`.

QA visual da marca no app web (01/12/2026, PR #6) ✅: logotipo com símbolo terracota, tela de entrar e estado "Ouvindo sua reunião" iguais ao FigCraft, ícone de app no login, estados vazios com o símbolo. Ficam para depois (layout): selos de status em todas as linhas da lista, andamento horizontal no processamento, falha em dois cards e linha do tempo do áudio na reunião.

Layout do app alinhado ao app-web-v2 (01/12/2026, PR #8) ✅: selos de status (Pronta, Processando, Na fila, Falhou) em todas as linhas da lista; andamento horizontal em 4 etapas no processamento, guiado pelo SSE (sem polling novo); card de login centralizado em desktop e 390 px; linha do tempo do áudio na reunião, com as falas coloridas por falante e clique que leva ao trecho da transcrição. Testado no demo e contra a API local. FigCraft atualizado (quadros 26 a 30 na página "08 · App web: fluxos e estados"). Ficam para depois: tela de falha em dois cards (espera o `errorCode` no front), bandeiras de decisão na linha do tempo (a API precisa devolver `decisions[].startSec`) e quadro mobile da linha do tempo.

Tela de falha por `errorCode` (01/12/2026, PR #9) ✅: falha da reunião em dois cards. O card principal traz título curto, explicação e ação por código: reprocessar, enviar outro áudio ou reprocessar mais tarde por causa da cota. O card "O que aconteceu" mostra as etapas, o código e o suporte. O `errorCode` é lido do detalhe e do evento SSE `status`; vazio = sem falha, desconhecido = `INTERNAL`. O selo "Falhou" foi para baixo da data. No demo há exemplos de falha e a rota `?id=falha-<CODIGO>`. FigCraft atualizado (quadros 31 a 34 na página 08, incluindo a linha do tempo no celular, e o quadro 12 corrigido). Testado no demo, sem a API local. Ficam para depois: bandeiras de decisão na linha do tempo (a API precisa devolver `decisions[].startSec`).

FigCraft em dia com os PRs #1, #2, #5 e #6 (01/12/2026, PR #11) ✅: quadros 35 a 44 na página 08. Cobrem Perguntar e Compartilhar "Em breve" (desktop e 390), fila com posição e previsão (desktop e 390), reprocessar recusado (409), teto diário (403) e formatos da API no envio, preferências fora do demo, boas-vindas com o logotipo e vazio de busca e de filtro das Tarefas. A página 00 ganhou o quadro de og.png e dos ícones maskable e apple-touch. Referência capturada do web/ no demo e em modo real com uma API simulada. Divergências entre código e design listadas no PR #11 (toast sempre verde, selo "Em breve" quebrando no menu do celular, entre outras).

Divergências do PR #11 corrigidas (01/12/2026, PR #12) ✅: toast com tons sucesso, aviso e erro (ícone e cor dos tokens; 409 do reprocessar como aviso), selo "Em breve" compacto em uma linha no menu do celular, `ShareModal` sem o aviso inalcançável, modal de erro de envio igual aos quadros 07/40, quadros 02/42 com o campo do nome (o código mantém o pedido, usado nos resumos) e quadro 17 com a marca Fala e escuta. FigCraft: variantes do toast na pág. 03 e quadros 02, 07, 15, 17, 37, 39 e 42 na pág. 08. Testado no demo em 1440 e 390.

Landing na direção D (02/12/2026) ✅: a landing de `web/` trocou o terracota pela direção D aprovada (céu, navy `#0E1A2B`, azul vivo `#2459E8`, Bricolage Grotesque 800 + Inter). Todas as seções foram mantidas, menos o "antes e depois", que virou a faixa "Fatos, não promessas". Perguntar e Compartilhar saíram da landing, e a extensão aparece só no FAQ, como próxima versão. Animações em CSS + IntersectionObserver: topo em sequência, nuvens, cards flutuando com parallax, linha do tempo tocando e menu em pílula que ganha fundo ao rolar. Com prefers-reduced-motion, nada se move. Formulário com estados de carregando, sucesso e erro, ligado ao `POST /api/waitlist`. As páginas legais usam o mesmo topo e rodapé. Tokens `ld-*` só na landing: as telas do app e os ícones continuam em terracota até a etapa própria. `og.png` regerado na D. Lighthouse mobile: performance 93 → 100 e acessibilidade 96 → 100. FigCraft: quadro "Landing D · completa" na página "Landing v2", com 1440, 390, estados, animações e og.png.

Paleta D no produto inteiro (02/12/2026) ✅: o app, as páginas legais, os ícones e a extensão trocaram o terracota e o creme pela paleta da landing: navy `#0E1A2B`, azul vivo `#2459E8`, céu, névoa `#F4F7FB`, ardósia e branco. A fonte de tokens agora é uma só: `web/app/globals.css` define a paleta, os nomes do app (`bg`, `ink`, `line`...) apontam para ela, e os `ld-*` da landing saíram. Contraste AA conferido em texto, botões, selos e estados. As cores dos falantes mudaram para seis tons sem azul, distintos entre si e do azul de ação: o falante 1 da landing era azul. A API (`SpeakerPalette`) devolve os hex novos, e o web aceita os antigos. Títulos de tela em Bricolage Grotesque 800, como na landing. Símbolo "Fala e escuta" com a fala em navy e a escuta em azul. Ícones: favicon SVG que fica branco em abas escuras, PNGs 16/32/192/512, maskable, apple-touch e extensão, todos gerados por `docs/icone/gerador/icones_d.py`. O `theme_color` é navy. Na extensão, popup e pílula de gravação usam a paleta D. FigCraft: página 00 · Marca (quadros "marca" e "compartilhamento-e-icones"), página 03 · Componentes e página 08 (quadro único com as 35 telas). Testado no demo em 1440 e 390.

## MVP (v0.1)
| # | Etapa | Status |
|---|---|---|
| 1 | Base do backend (`api/`): Spring Boot 3 + Java 21, Postgres + pgvector no docker-compose, schema da seção 5, endpoint da lista de espera ligado à landing | ✅ |
| 2 | Spike de diarização: sherpa-onnx na JVM com áudio PT-BR (risco técnico) | ✅ viável (ver `spikes/diarizacao/RESULTADO.md`). Carga medida em ARM64 (Apple M5, 01/12/2026), pelo spike e pelo `SherpaDiarizer` do `api/`: 5 a 120 min, RTF ~0,07 com 1 thread (2 e 4 threads não aceleram), RSS ~950 MB por 1 h e ~1,7 GB por 2 h. **Cabe na VM de 2 OCPU / 12 GB** com 1 thread (padrão agora) e `-Xmx1536m`; estimativa na Ampere: 12 a 21 min por hora de áudio, ~70 a 120 h de áudio/dia (o teto é a Groq, 8 h/dia). Falta confirmar na VM (`rodar-carga.sh`) e com áudio real |
| 3 | Login: Google (OAuth2) ou código de 6 dígitos por e-mail, sem senha (decisão de 29/11/2026), + JWT e Turnstile | ✅ código e testes. Falta configurar o Google Cloud, o Turnstile e o SMTP |
| 4 | Upload + fila no Postgres (`FOR UPDATE SKIP LOCKED`) + worker (um job por vez) | ✅ código e testes, com providers falsos. **Validado no Postgres real (CI, 01/12/2026):** migrations do zero, `SKIP LOCKED` com 8 consumidores concorrentes (cada job entregue uma vez), job travado recuperado, e upload → job → worker → pipeline → DONE com áudio apagado |
| 5 | Pipeline: ffmpeg → Groq Whisper → diarização → alinhamento → apagar áudio | ✅ código e testes; sherpa rodou de verdade. Falta testar ffmpeg real, Groq com chave e a imagem ARM |
| 6 | Resumo, decisões e tarefas (Groq LLM, map-reduce, JSON validado) | ✅ código e testes (sem chamada real à Groq) |
| 7 | Controle de cota da Groq (hora/dia, previsão na fila, limite por usuário) | ✅ código e testes (livro `groq_usage`, adiamento no worker, previsão, teto diário, reset mensal, e-mail "reunião pronta"); sem chamada real à Groq |
| 8 | App web: telas do MVP em código (front começou em 29/11/2026 com API simulada) + SSE + e-mail "reunião pronta" | ✅ telas ligadas à API real (01/12/2026): login por e-mail, upload, fila e SSE até o resumo, tarefas e conta testados com API + Postgres locais (PR #5). Perguntar e Compartilhar ficam "em breve". Falta testar o login Google e o Turnstile com chaves reais |
| 9 | Infra: VM Oracle Always Free, Caddy, GitHub Actions, backup, Cloudflare Pages | 🟡 CI pronto (`.github/workflows/ci.yml`: api com `./mvnw verify` + Postgres `pgvector/pgvector:0.8.0-pg16`; web com lint e build). Infra pronta para a VM (01/12/2026): Dockerfile multi-arch, `infra/docker-compose.prod.yml` + Caddy, deploy com rollback (`infra/scripts/`), backup/restore com Object Storage, workflows `deploy.yml` (inativo sem secrets) e `infra.yml` (testa a stack no runner). Passo a passo em `docs/deploy.md`. Falta criar a VM, DNS, secrets e o projeto no Cloudflare Pages |
| 10 | Beta fechado: convites da lista de espera e áudios de teste PT-BR | ⏳ |

## v0.2
Link compartilhável · extensão do Chrome (código começou em 29/11/2026, em `extension/`) · Perguntar (RAG com citações) · tela de tarefas · modelos de reunião.

**Status em 01/12/2026:** no app web, Perguntar e Compartilhar aparecem com o selo "Em breve" no modo real até a v0.2 (flags em `web/lib/features.ts`, ligadas por `NEXT_PUBLIC_FEATURE_ASK` e `NEXT_PUBLIC_FEATURE_SHARE`). No modo demo continuam funcionando. O front já segue `docs/api-contrato.md` (`expiresInDays` no POST de compartilhamento).

## v0.3+
Gravador desktop · opção de manter áudio · integração com o Arara.

## Ambiente local (29/11/2026)
- Java 21 (Temurin, arm64) instalado. Build com **Maven Wrapper** (`./mvnw`), sem Maven global.
- **Validação com Postgres real acontece no CI** (service container do GitHub Actions). Os testes `*IT` ficam pulados no `./mvnw verify` local sem `OUVIRA_IT=true`.
- O CI achou um bug que os testes com mocks não pegavam: a V6 recriava `groq_usage` (já criada na V2) e as migrations não subiam num banco do zero. Corrigido na própria V6.
- **Docker não instalado.** O `docker-compose` fica pronto, mas para rodar o Postgres localmente é preciso instalar Docker Desktop ou OrbStack (gratuitos para uso pessoal).

## Falta validar fora do CI
- ffmpeg real (o CI usa o conversor falso; `FfmpegAudioConverter` só tem teste com comando simulado).
- Groq com chave de verdade (Whisper e LLM; o CI nunca usa chave).
- Diarização sherpa-onnx e imagem Docker ARM (linux-aarch64) na VM Oracle.
- A imagem `pgvector/pgvector:0.8.0-pg16` do CI é a versão fixa da `pg16` do `docker-compose`; fixar a mesma tag lá quando for para a VM.
