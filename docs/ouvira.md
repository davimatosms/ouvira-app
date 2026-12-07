# Ouvira — Transcrição e resumo de reuniões em PT-BR (100% free tier)

> Nome: **Ouvira** (de "ouvir", mesmo final do Arara: o Arara escreve o que você fala, a Ouvira escuta a reunião por você). Domínios livres em 28/11/2026: ouvira.app e ouvira.app.br.
> **Todas as peças deste documento são gratuitas**, da hospedagem ao app.
> **Onde o desenvolvimento está (04/12/2026):** `docs/estado-do-desenvolvimento.md` (o que está pronto, parcial e pendente, e o que ainda não foi verificado). **Como as integrações Notion, Trello e Slack são construídas:** `docs/arquitetura-integracoes.md`. Contrato das rotas: `docs/api-contrato.md`; deploy: `docs/deploy.md`.

## 1. O que é

Plataforma web que transforma reuniões em **transcrição separada por quem falou, resumo, decisões e tarefas**, otimizada pra português brasileiro.

### Fluxo
1. **Quem grava** (dono da conta) captura o áudio da reunião. O caminho principal é a **extensão do Chrome**: grava o áudio da aba (Meet, Teams, Zoom web) e, ao clicar em "Parar", envia sozinha para a conta (`POST /api/meetings`). Importar um arquivo pela web é o caminho secundário. Gravador desktop fica para depois.
2. O servidor transcreve, identifica os falantes e gera resumo, decisões e tarefas.
3. Tudo fica salvo **no perfil de quem gravou**: transcrição, resumo, decisões, tarefas e os nomes dados aos falantes.
4. **O áudio fica guardado na conta de quem gravou: 7 dias no plano Grátis e 1 ano nos planos pagos (ouvir de novo é recurso pago). Pode ser apagado a qualquer momento. Uso para treino de IA só com aceite opcional (desligado por padrão).** (`AUDIO_RETENTION_DAYS_FREE` 7 e `AUDIO_RETENTION_DAYS` 365; o áudio é guardado em Opus/Ogg para ocupar pouco disco; o aceite de treino é registrado com data e versão do texto, por causa da LGPD).
5. Opcional: o dono gera um **link compartilhável** com o resumo pros participantes, que não precisam ter conta.
6. Depois, ele pode **perguntar sobre todas as suas reuniões** ("o que ficou decidido sobre o prazo do projeto X?"), com resposta citando a reunião e o trecho.
7. Extras inspirados no Read.ai, todos no código: **tópicos com marcação de tempo, perguntas em aberto e tempo de fala** por falante; **coach de fala** (ritmo, vícios de linguagem, interrupções); **e-mail de recapitulação** e **resumo da semana**; **enviar tarefas e resumo para Notion, Trello e Slack**; **equipes** com reuniões compartilhadas (o áudio nunca é compartilhado).

### Por que tem espaço
| Problema hoje | Como a Ouvira resolve |
|---|---|
| Ferramentas como Otter, Fireflies e tl;dv são pensadas pro inglês | Foco em PT-BR (modelos, prompts, termos) |
| Diarização fraca em português nas opções gratuitas | Diarização como recurso principal |
| Resumos genéricos | Templates por tipo de reunião (daily, 1:1, entrevista, aula, cliente) |
| Exigem bot entrando na call | Extensão e upload, sem bot |

---

## 2. Stack gratuita completa

| Camada | Escolha (grátis) | Limite que importa |
|---|---|---|
| **Servidor** | Oracle Cloud Always Free — VM ARM Ampere A1 | 2 OCPUs e 12 GB de RAM (limite reduzido em jun/2026); exige cartão só pra verificação |
| **Backend** | Java 21 + Spring Boot 3 | — |
| **Banco** | PostgreSQL + pgvector, na mesma VM | Disco da VM |
| **Fila de jobs** | O próprio Postgres (`FOR UPDATE SKIP LOCKED`) | Economiza RAM (sem RabbitMQ) |
| **Transcrição** | Groq API — Whisper large-v3 (ou large-v3-turbo) | 20 req/min, 2.000 req/dia, 7.200 s de áudio/hora, 28.800 s/dia (~8 h/dia), arquivos até 25 MB; não treina com os dados |
| **Diarização** | sherpa-onnx (API Java) na CPU da VM | Só CPU |
| **LLM** (resumo, tarefas, perguntas) | Groq API — `openai/gpt-oss-120b` (o Llama 3.3 70B saiu do plano gratuito; conferido em 29/11/2026) | Limite de tokens por minuto (conferir no console da Groq) |
| **Embeddings** | Modelo multilíngue pequeno via ONNX dentro do Java | Só CPU |
| **Processamento de áudio** | ffmpeg na VM | — |
| **Front** | Next.js no Cloudflare Pages | — |
| **HTTPS + proxy** | Caddy na VM (certificado automático) | — |
| **Domínio** | Subdomínio gratuito (ex.: DuckDNS) | Domínio próprio fica pra depois |
| **Login** | Spring Security: OAuth2 com Google **ou** código de 6 dígitos por e-mail (sem senha), JWT; Cloudflare Turnstile contra robôs | O código gasta a cota de e-mail (100/dia) |
| **E-mail** (aviso de "reunião pronta") | Oracle Email Delivery (Always Free) | 100 e-mails/dia |
| **Backup do banco** | `pg_dump` diário pro Object Storage do Always Free | Espaço limitado; guardar só os últimos dias |
| **Extensão** | Chrome Manifest V3 | Publicar na Chrome Web Store tem taxa única; no início, distribuir pelo GitHub (modo desenvolvedor) |
| **CI/CD** | GitHub Actions + GitHub Container Registry | Grátis pra repositório público |
| **Monitoramento** | Spring Boot Actuator + Oracle Monitoring (Always Free) | — |

**O que fica de fora de propósito:**
- **Gemini no plano gratuito:** os dados enviados podem ser usados pelo Google pra melhorar produtos e lidos por revisores humanos. Com conversas de terceiros, isso é problema de LGPD.
- **APIs com créditos de teste que acabam** (Deepgram, AssemblyAI etc.): não sustentam o produto.
- **GPU paga e bot de reunião:** não existem opções gratuitas viáveis.

---

## 3. Arquitetura

```
 Entradas                                 Oracle VM ARM (Always Free)
┌──────────────────┐            ┌─────────────────────────────────────────────────┐
│ Web (Cloudflare  │──HTTPS────►│ Caddy (HTTPS)                                   │
│  Pages, Next.js) │            │   │                                             │
│  - upload        │◄───SSE─────│   ▼                                             │
│  - telas         │            │ Spring Boot (Java 21)                           │
├──────────────────┤            │   ├── Auth (Google/código + JWT)                │
│ Extensão Chrome  │──HTTPS────►│   ├── Upload ──► disco temporário               │
│  (grava a aba)   │            │   ├── JobWorker (lê fila no Postgres)           │
└──────────────────┘            │   │     1. ffmpeg: mono 16 kHz, comprime, corta │
                                │   │     2. Groq Whisper ──► texto + timestamps  │
         Groq API ◄─────────────┼───┤     3. sherpa-onnx ──► quem falou quando    │
   (Whisper + LLM)              │   │     4. Aligner ──► transcrição por falante  │
                                │   │     5. Groq LLM ──► resumo/decisões/tarefas │
                                │   │     6. embeddings ONNX ──► pgvector         │
                                │   │     7. guarda o áudio + notifica (SSE/e-mail)│
                                │   ├── Ask (RAG) ──► busca híbrida ──► Groq LLM  │
                                │   ├── Share links, Equipes (MeetingAccess)      │
                                │   ├── Coach (SpeechCoach, sem LLM)              │
                                │   ├── E-mails (recap, resumo da semana) ──► SMTP│
                                │   ├── Integrações (TaskExporter) ──► Notion,    │
                                │   │     Trello, Slack (tokens AES-GCM)          │
                                │   └── Jobs agendados (purga do áudio, semanal)  │
                                │ PostgreSQL + pgvector (dados + fila)            │
                                └─────────────────────────────────────────────────┘
```

**Tudo em Java**, sem Python: a transcrição é uma chamada HTTP pra Groq, e a diarização e os embeddings rodam via ONNX dentro da JVM.

**Camadas (MVC):** `controller` (só HTTP) → `service` (regras) → `repository` (Spring Data JPA), com `model`, `dto` (records), `config`, `exception` (erros em PT-BR) e `provider` (fornecedores atrás de interfaces). Pacote base: `api/src/main/java/app/ouvira/api/`. Migrações Flyway V1 a V14 em `api/src/main/resources/db/migration`.

### Interfaces (pra trocar de fornecedor sem reescrever)
```java
public interface SpeechToText {
    Transcript transcribe(Path audio, String language);      // palavras/segmentos + timestamps
}
public interface Diarizer {
    List<SpeakerSegment> diarize(Path audio);                // [inicio, fim, speakerId]
}
public interface LlmClient {
    <T> T structured(String prompt, Class<T> schema);        // resposta em JSON validado
}
```
Implementações: `GroqSpeechToText`, `SherpaDiarizer`, `GroqLlmClient` (e `OnnxEmbedder` para a interface `Embedder`). Sem as chaves ou modelos, valem os falsos de `FakeProvidersConfig` e `FakeEmbedder`, o que mantém os testes e o dev local sem rede. Free tiers mudam sem aviso; com isso, trocar um deles é só uma nova classe.

Os destinos de exportação seguem o mesmo padrão: `TaskExporter` (`NotionExporter`, `TrelloExporter`, `SlackExporter`). Ver `docs/arquitetura-integracoes.md`.

### Orçamento de RAM (12 GB)
| Processo | Estimativa |
|---|---|
| PostgreSQL + pgvector | 1–2 GB |
| Spring Boot (API + worker) | 1–2 GB |
| Modelos ONNX (diarização + embeddings) | ~1 GB |
| Caddy, SO, folga | restante |

Rodar **um job de cada vez** no worker pra não estourar CPU e RAM.

---

## 4. Pipeline em detalhe

1. **Upload:** o cliente envia o áudio; a API salva em disco temporário, cria `meeting(status=QUEUED)` e insere um job na tabela `job`.
2. **Worker** pega o próximo job com `SELECT ... FOR UPDATE SKIP LOCKED`.
3. **ffmpeg:** converte pra mono 16 kHz, comprime em Opus/MP3 de baixa taxa (uma hora fica abaixo de 25 MB) e, se ainda passar do limite, corta em pedaços nos silêncios.
4. **Groq Whisper:** transcreve cada pedaço com timestamps; o Java junta os pedaços ajustando os tempos.
5. **sherpa-onnx:** diariza o áudio completo e devolve segmentos `[inicio, fim, SPEAKER_n]`.
6. **Aligner:** cada trecho de fala recebe o falante com maior sobreposição de tempo; trechos seguidos do mesmo falante viram um turno.
7. **Groq LLM, em partes (map-reduce):** resume blocos de ~2,5k tokens (cabem nos 8K TPM do plano grátis) e depois junta, gerando JSON com `resumo`, `decisoes[]`, `tarefas[{responsavel, tarefa, prazo}]`, **`topics`** (3 a 8, com `startSec`/`endSec`) e **`openQuestions`** (até 8), validado com Bean Validation. Prompts por tipo de reunião em `api/src/main/resources/prompts/` (`tipo-daily`, `tipo-1-1`, `tipo-entrevista`, `tipo-aula`, `tipo-cliente`, `tipo-geral`).
8. **Indexação** (`ChunkIndexer`): trechos de ~600 caracteres da transcrição, embeddings de 384 dimensões (`OnnxEmbedder`), gravados em `chunk` com `tsvector`. Falhar ao indexar não derruba a reunião; reuniões antigas não são indexadas sozinhas.
9. **Finalização:** guarda o áudio (Opus/Ogg mono 32 kbps, com prazo de retenção), muda o status pra `DONE`, soma o uso mensal e avisa o usuário (SSE na tela e e-mail de recapitulação ou aviso simples, conforme as preferências).
10. **Falha:** retry com espera crescente; depois de N tentativas, status `FAILED` com opção de reprocessar (enquanto o áudio ainda existir).

### Controle de cota da Groq
O limite é **por conta**, ou seja, dividido entre todos os usuários:
- O worker mantém um contador de segundos de áudio enviados na última hora e no dia, e só pega um job novo se couber na cota.
- Limite por usuário no beta (ex.: X horas por mês).
- Se a cota do dia acabar, o job espera na fila e o usuário vê "na fila — previsão: amanhã cedo".

### Nomear falantes
A diarização devolve `SPEAKER_00`, `SPEAKER_01`... O usuário renomeia na tela da reunião. O LLM pode sugerir nomes quando alguém fala "valeu, Maria".

### RAG sobre as reuniões do usuário
- Busca híbrida no Postgres: full-text (`tsvector` com dicionário `portuguese`) + vetorial (pgvector), combinadas por Reciprocal Rank Fusion.
- Sempre filtrada por `chunk.owner_id`: cada um só pesquisa as próprias reuniões (reuniões de equipe não entram na busca). `POST /api/ask`, até 500 caracteres, 6 perguntas por minuto por usuário e no máximo 80% da cota diária de tokens da Groq (o resto é do resumo). As citações vêm dos trechos encontrados, nunca do modelo.
- A resposta traz citações clicáveis que abrem a reunião no trecho exato.

### Recursos além do pipeline (arquitetura resumida)

| Recurso | Como é construído | Onde |
|---|---|---|
| **Áudio guardado** | Ao fim do pipeline o áudio vira Opus/Ogg e fica em `AUDIO_DIR` (`AudioStorage`); `meeting.audio_expires_at` = hoje + a retenção do plano de quem gravou (7 dias no Grátis, 365 nos pagos; `PlanService`). `GET /api/meetings/{id}/audio` serve com `Range` e só nos planos pagos (`402` no Grátis); `DELETE` apaga só o áudio. Job diário `AudioService` (cron `AUDIO_PURGE_CRON`, 03:30) apaga os vencidos e mantém a transcrição. | `AudioService`, `LocalAudioStorage`, V11 |
| **Aceite de treino de IA** | Desligado por padrão. `GET\|PUT /api/me/training-consent`; cada aceite e revogação vira linha em `training_consent_event` (data e versão do texto, `TRAINING_CONSENT_VERSION`); revogar marca `meeting.training_excluded_at`. **Ainda não existe pipeline de treino** (o TODO está em `TrainingConsentService`). | `TrainingConsentService`, V11 |
| **Tópicos, perguntas em aberto, tempo de fala** | Tópicos e perguntas vêm do mesmo pedido do resumo (sem chamada extra, `summary.topics_json` e `open_questions_json`). O tempo de fala (`speakerStats`) é calculado na leitura (`SpeakerStats`). | `SummaryService`, V12 |
| **E-mails** | `MeetingNotifier` manda a recapitulação (ou o aviso simples) quando a reunião fica pronta; `WeeklyDigestService` manda o resumo da semana às sextas 17h (`OUVIRA_TIMEZONE`), com descadastro por token HMAC (`GET /api/public/unsubscribe`). Preferências em `GET\|PUT /api/me/preferences`. SMTP é o Oracle Email Delivery; sem `SMTP_HOST` o e-mail só vai pro log. | `MeetingNotifier`, `WeeklyDigestService`, `EmailComposer`, `SmtpEmailSender`, V12 |
| **Coach de fala** | Classe pura `SpeechCoach` (sem LLM): palavras por minuto, vícios de linguagem, monólogo mais longo e interrupções por falante. Resultado em `coach_report` (JSONB), recalculado se `SpeechCoach.VERSION` mudar. `GET /api/meetings/{id}/coach` e `GET /api/me/coach/trends`. | `SpeechCoach`, `CoachService`, V14 |
| **Equipes** | `team`, `team_member` (papéis `dono` e `membro`), `team_invite` (por e-mail), `meeting_team` (reunião compartilhada com a equipe). `MeetingAccess` decide quem lê; `requireAudioAccess` é o ponto único do áudio e só a dona passa. `?scope=minhas\|equipe:{id}` em `/api/meetings` e `/api/tasks`. | `TeamService`, `MeetingAccess`, `ScopeController`, V14 |
| **Integrações** | Notion, Trello e Slack por `TaskExporter`, OAuth com `state` assinado e tokens cifrados com AES-256-GCM. Detalhes em `docs/arquitetura-integracoes.md`. | `IntegrationService`, `TokenCipher`, V13 |
| **Link compartilhável** | `share_link` com token, validade e transcrição opcional; página pública estática `/c/` no web. | `ShareService`, V8 |

---

## 5. Modelo de dados

Resumo; o esquema completo está nas migrações `V1` a `V14`.

```
app_user(id, email, name, created_at, monthly_seconds_used, notify_email, recap_email,
         weekly_email, weekly_sent_at, training_consent_at, training_consent_version)
meeting(id, owner_id, title, source, started_at, duration_s, status, language, template,
        error_code, audio_path, audio_size_bytes, audio_content_type, audio_expires_at,
        training_excluded_at, created_at)
speaker(id, meeting_id, label, display_name)
segment(id, meeting_id, speaker_id, start_ms, end_ms, text)
summary(meeting_id, summary_md, decisions_json, topics_json, open_questions_json, model, created_at)
task(id, meeting_id, assignee_text, description, due_date, done)
chunk(id, meeting_id, owner_id, start_ms, end_ms, speaker_ids, text,
      tsv tsvector, embedding vector(384), embedding_model)
share_link(id, meeting_id, token, expires_at, include_transcript)
job(id, meeting_id, step, status, attempts, audio_path, error, locked_at, run_after, updated_at)
groq_usage(window_start, audio_seconds, requests)
training_consent_event(id, user_id, action ACCEPTED|REVOKED, version, created_at)   -- V11
coach_report(meeting_id, version, report_json, computed_at)                          -- V14
team(id, name, owner_id)  team_member(team_id, user_id, role)  team_invite(team_id, email, status)
meeting_team(meeting_id, team_id, shared_by, shared_at)                              -- V14
integration(id, owner_id, type, access_token_enc, account_name, created_at)          -- V13, UNIQUE(owner_id, type)
```
Também existem `login_code`, `waitlist`, `invite` e `feedback` (login sem senha, lista de espera e beta fechado).

---

## 6. Telas da web

- **Minhas reuniões:** lista com status (na fila, processando, pronta), busca e filtros.
- **Reunião:** transcrição com falantes coloridos e renomeáveis; resumo, decisões e tarefas editáveis; botão "Compartilhar".
- **Perguntar:** chat sobre todas as reuniões do usuário, com citações.
- **Tarefas:** todas as tarefas de todas as reuniões, com check de feito.
- **Link compartilhado:** página pública só com o resumo (e a transcrição, se o dono permitir), com "feito com Ouvira" no rodapé.
- **Reunião (abas):** além de resumo e transcrição, tópicos com tempo, perguntas em aberto, tempo de fala, coach de fala, player do áudio guardado e "Enviar para..." (Notion, Trello, Slack).
- **Conta:** uso, preferências de e-mail, aceite de treino de IA, integrações, equipes e convites. Retorno do OAuth em `/app/integracoes`.
- **Equipes:** reuniões compartilhadas (filtro "Equipe" na lista) e gestão de membros.
- Mapa completo das telas: `docs/app-telas.md`. No FigCraft, a página "13 · App web: novos recursos" mostra tópicos, perguntas em aberto, tempo de fala, coach, áudio guardado, "Enviar para...", conta, equipes e os dois e-mails.

---

## 7. Identidade visual

### Análise da concorrência (cores medidas nos sites em 28/11/2026)

| App | Cores principais | Leitura |
|---|---|---|
| Otter | `#144FFF` azul elétrico, `#22282F`, `#F3F3F3` | Azul SaaS clássico |
| tl;dv | `#1D1DFF` azul, `#000082` marinho, `#EDEDED` | Azul + marinho |
| Read.ai | `#4C47CC` índigo, `#F5F5FA` | Índigo |
| Krisp | `#7261FB` violeta, `#131032` marinho | Violeta |
| Fireflies | `#7A5AF8` roxo sobre fundo preto | Roxo escuro |
| MeetGeek | `#5521B5` roxo profundo, `#374151` | Roxo |
| Granola | `#B2C248` / `#5B6F00` verde-oliva, fundo `#F7F7F2` | Off-white quente, "caderno" |
| Tactiq | Pastéis (`#FCFACB`, `#FBE5ED`, `#E6F8E1`), fundo `#FAF9F5` | Off-white quente, editorial |
| Fathom | `#00BEFF` ciano, `#FFF58C` amarelo, `#FFA8BB` rosa sobre preto | Vibrante |

**Conclusões:**
- 6 de 9 usam azul, índigo ou roxo: virou a "cor padrão" da categoria, e quem usa se mistura.
- Os mais recentes (Granola, Tactiq) fogem disso com fundo off-white quente e um ar mais humano.
- Nenhum usa laranja ou terracota, então esse espaço está livre.

### Paleta da Ouvira: direção D (02/12/2026)

> Até 02/12/2026 a marca era terracota `#C2410C` sobre off-white quente `#FAF7F2`. A direção D (céu, navy e azul vivo), aprovada na landing (PR #15), passou para o app inteiro, os ícones e a extensão. A tabela antiga fica no histórico do git.

| Papel | Cor | Token (`web/app/globals.css`) | Uso |
|---|---|---|---|
| Navy | `#0E1A2B` | `navy` = `ink` | Texto principal, metade "fala" do símbolo, fundo do ícone |
| Azul vivo | `#2459E8` | `azul` | Ação: botões, links, foco, metade "escuta" |
| Azul hover / pressionado | `#1D4ED0` / `#1A43B5` | `azul-2` / `azul-3` | Hover, links pequenos |
| Azul suave / borda | `#E3ECFD` / `#BBD3F9` | `azul-soft` / `azul-line` | Item selecionado, chips ativos |
| Céu | `#CFE0F2` (`#EAF2FB`) | `ceu` / `ceu-2` | Fundos de destaque, seleção de texto |
| Névoa | `#F4F7FB` | `nevoa` = `bg` | Fundo das páginas |
| Ardósia | `#4A5A70` | `ardosia` = `ink-2` | Texto secundário |
| Texto discreto | `#5E6E85` | `mute` | Metadados |
| Linha | `#DCE4EE` | `linha` = `line` | Divisórias, contornos |
| Branco | `#FFFFFF` | — | Cards, painéis |
| Estados | `#15803D` / `#B45309` / `#B91C1C` | `ok` / `warn` / `err` (+ `-soft`) | Pronta, processando, falhou |

**Fonte única de tokens:** os valores existem só em `web/app/globals.css`. Os nomes semânticos do app (`bg`, `ink`, `line`...) apontam para a paleta, e a landing usa os mesmos tokens (os `ld-*` saíram). `web/lib/tokens.ts` lê as cores dos falantes de lá. A extensão (`extension/src/popup.css`) e os geradores de design (`docs/design/componentes/ui.py`) repetem os mesmos hex.

**Tipografia:** títulos de tela (h1 e títulos de estado e de modal, 22 px ou mais) em Bricolage Grotesque 800, como na landing; texto e interface em Inter. A grotesca pesada dá a voz da marca na entrada de cada tela, e a Inter mantém listas, transcrição e cards densos fáceis de ler.

**Contraste (WCAG, conferido em 02/12/2026):**
- Branco sobre o azul: 5,72:1 (AA) · branco sobre o azul hover: 6,88:1
- Navy sobre a névoa: 16,3:1 · ardósia sobre a névoa: 6,5:1 · texto discreto: 4,8:1 (4,6:1 sobre `soft`)
- Azul como texto no branco: 5,7:1 · no azul suave: 4,8:1
- Selos: verde 4,6:1, âmbar 4,5:1, vermelho 5,3:1 e cinza (ardósia) 6,0:1 sobre os fundos suaves

### Cores dos falantes (transcrição)
Seis cores, todas com contraste ≥ 4,9:1 sobre o branco e ≥ 4,5:1 sobre a névoa. A distância entre elas é ≥ 16 (CIEDE2000), e de pelo menos 24 do azul de ação e do navy: nenhuma é azul, para não confundir falante com link ou botão. O terracota da marca antiga virou o falante 4.

| Falante | Cor |
|---|---|
| 1 | `#0F766E` verde-petróleo |
| 2 | `#86198F` ameixa |
| 3 | `#A16207` mostarda |
| 4 | `#C2410C` terracota |
| 5 | `#4D7C0F` oliva |
| 6 | `#BE185D` magenta |

A partir do 7º falante, repetir a sequência com um marcador extra (ícone ou inicial). A API devolve esses hex (`SpeakerPalette.java`); o web também reconhece a sequência antiga.

### Marca: "Fala e escuta" (01/12/2026)

> O mascote (lobo-guará 3D e os estudos anteriores) foi descartado em 01/12/2026 em favor de uma marca abstrata. O histórico fica na página "09 · Logo" do FigCraft.

**Conceito:** um círculo dividido por uma fresta vertical. A metade esquerda é cheia (quem fala) e a direita é um anel aberto (quem escuta). Lê como "conversa" e como "som" ao mesmo tempo. O espírito de glifo simples vem de marcas como a do Grok/xAI, mas o desenho é próprio.

**Construção** (círculo base de raio R):

| Parte | Medida |
|---|---|
| Furo concêntrico (lado direito) | 0,54R, então o anel tem 0,46R |
| Fresta | 0,16R |
| Eixo da fresta | 0,04R à esquerda do centro |
| Pontas | retas |

**Cores (paleta D):** fala em navy `#0E1A2B` e escuta em azul vivo `#2459E8`. Sobre navy: fala branca e escuta `#8FB1F7`. Numa cor só (`mono`): navy ou branco.

**Logotipo:**

| Item | Valor |
|---|---|
| Texto | "Ouvira" em Inter 600, letter-spacing -2% |
| Símbolo | 0,9 em de diâmetro, centrado na altura das maiúsculas |
| Espaço símbolo-texto | 0,28 em |

**Ícone de app:** squircle com o símbolo ocupando 56% da largura.

| Versão | Fundo | Símbolo |
|---|---|---|
| Navy (principal) | `#0E1A2B` | fala `#FFFFFF`, escuta `#2459E8` |
| Clara | `#F4F7FB` | fala `#0E1A2B`, escuta `#2459E8` |

**Tamanhos pequenos:** as variantes de 32 px e 16 px usam fresta de 2 px, pra não fechar na renderização. O `web/public/icon.svg` deixa a fala branca em abas escuras (`prefers-color-scheme`). Extensão do Chrome: 16 px solto (navy + azul), 48 e 128 px em squircle navy.

**Arquivos:** `icone/marca/*-d.svg` (símbolo, logotipo navy + azul e branco, ícone de app navy e claro, favicons de 32 e 16). Os arquivos terracota da mesma pasta ficam como histórico. Os SVGs são só paths, sem dependência de fonte.

**Regenerar:** `python3 -I docs/icone/gerador/icones_d.py` grava os mestres em `icone/marca/` e os PNGs de `web/public` (favicons, 192, 512, maskable com símbolo a 50% dentro da área segura, apple-touch 180) e de `extension/public/icons`. Usa a geometria de `docs/design/logo-abstrato/gerador.py` e o Chrome headless. A imagem de compartilhamento (`web/public/og.png`, 1200x630) sai de `python3 -I docs/design/compartilhamento/gerador.py`. O quadro do FigCraft ("00 · Marca") sai de `python3 -I docs/design/marca/gerador.py`. Na página "09 · Logo" ficam o histórico (lobo e 6 conceitos) e o quadro "Marca final".

**Uso:**
- Fundo névoa (`#F4F7FB`), branco ou navy (`#0E1A2B`), com respiro em volta.
- Não usar o azul de ação como cor de falante.
- Não distorcer, girar, nem mudar a proporção da fresta.

**Histórico (descartado):** de 28/11 a 01/12/2026 foram exploradas referências de ícone com mascote (3 imagens em `referencias/icone-referencia*.png`, só inspiração), variações v1 a v4 e um lobo-guará 3D gerado por IA (`icone/ouvira-icone-guara-gemini.png`, `icone/exportado/`). Nada disso é usado no produto.

### Pendências
- Definir a versão de modo escuro da paleta.
- Ver se o Arara tem paleta própria pra aproximar as duas marcas.

---

## 8. Roadmap

Legenda (estado em 04/12/2026): ✅ pronto no código e com testes · 🟡 pronto no código, falta validar ou ligar fora do CI · ⬜ pendente. Detalhes e lacunas em `docs/estado-do-desenvolvimento.md`.

### MVP (v0.1)
- [ ] 🟡 VM Oracle + docker-compose (Caddy, Postgres, Spring Boot) + deploy via GitHub Actions (`infra/`, `docs/deploy.md` e `.github/workflows/deploy.yml` prontos; a VM ainda não foi criada)
- [x] Login com Google ou código por e-mail (🟡 falta o client id do Google, o Turnstile e o SMTP reais)
- [x] Upload de arquivo → transcrição (Groq) → diarização (sherpa-onnx) → tela da reunião (🟡 sem execução real com a chave da Groq, ffmpeg e modelos sherpa)
- [x] Renomear falantes
- [x] Resumo, decisões e tarefas (Groq LLM)
- [x] Guardar o áudio na conta (retenção por plano: 7 dias no Grátis e 1 ano nos pagos, apagar a qualquer momento, player só nos pagos, player com `Range` e posição acompanhando o áudio; 🟡 comportamento visual não conferido num navegador real)
- [x] Controle de cota da Groq na fila (`groq_usage`, `GroqQuotaService`)
- [x] Beta fechado: lista de espera, convites e feedback

### v0.2
- [x] Link compartilhável do resumo
- [x] 🟡 Extensão do Chrome gravando a aba do Meet/Teams e enviando ao parar (código pronto em `extension/`; falta publicar na Chrome Web Store e criar o client id do Google)
- [x] Perguntas sobre todas as reuniões (RAG com citações) (🟡 falta o modelo ONNX de embeddings na VM; sem histórico de perguntas)
- [x] Tela consolidada de tarefas (só "minhas": o escopo de equipe da API ainda não está na tela)
- [x] Templates por tipo de reunião

### Pós-v0.2 (inspirado no Read.ai, feito em 04/12/2026)
- [x] Tópicos com tempo, perguntas em aberto e tempo de fala
- [x] E-mail de recapitulação, resumo da semana, preferências e descadastro
- [x] Aceite opcional de treino de IA, com registro de aceite e revogação (o pipeline de treino em si não existe)
- [x] Enviar tarefas e resumo para Notion, Trello e Slack (🟡 nenhum dos três foi testado contra a API real; `docs/arquitetura-integracoes.md`)
- [x] Coach de fala (ritmo, vícios de linguagem, interrupções, tendências)
- [x] Equipes com convites e reuniões compartilhadas (⬜ cancelar convite e renomear equipe ainda não estão na tela; escopo de equipe nas tarefas também não)

### v0.3+
- [ ] Gravador desktop (mic e sistema em trilhas separadas, o que melhora muito a diarização)
- [ ] Pipeline de treino de IA com os áudios de quem aceitou
- [ ] Histórico das perguntas do Perguntar
- [ ] Integração com o Arara (mesma família de apps)

---

## 9. Limites e cuidados

- **Capacidade total ~8 h de áudio por dia** (somando todos os usuários), por causa do limite da Groq. Dá pra beta e primeiros usuários.
- **Diarização na CPU** é mais lenta e um pouco menos precisa que soluções com GPU.
- **Free tiers mudam sem aviso:** a Oracle cortou o dela pela metade em 2026. As interfaces da seção 3 existem pra isso.
- **Disponibilidade da VM ARM:** às vezes a Oracle fica sem capacidade na região; pode ser preciso tentar mais de uma vez.
- **LGPD:** política de privacidade, termos de uso, áudio guardado com prazo de retenção e apagável a qualquer momento, exclusão de conta e dados (inclui os áudios), e treino de modelos só com aceite opcional (desligado por padrão, com histórico de aceite e revogação).
- **Consentimento:** lembrar quem grava de avisar os participantes; a extensão pode oferecer uma mensagem pronta pra colar no chat.
- **Qualidade em PT-BR:** montar um conjunto de áudios de teste (sotaques, ruído, várias pessoas falando ao mesmo tempo) antes de trocar de modelo.

---

## 10. Estrutura do repositório

```
ouvira/
├── api/          # Spring Boot (Java 21): API + worker + modelos ONNX
├── web/          # Next.js (Cloudflare Pages)
├── extension/    # Extensão Chrome
└── infra/        # docker-compose (Caddy, Postgres), scripts de backup, workflows do GitHub Actions
```

Desenvolvimento local: o mesmo `docker-compose` (Postgres + pgvector + API) com uma chave gratuita da Groq.

---

## 11. Por que é um bom projeto de portfólio
- **Backend Java de ponta a ponta:** API, segurança, fila no Postgres, processamento assíncrono, controle de cota, integração com modelos ONNX na JVM.
- **Dados e IA:** ASR, diarização, alinhamento temporal, RAG híbrido no Postgres, LLM com saída estruturada.
- **Infra enxuta:** produto real rodando com custo zero numa única VM.
