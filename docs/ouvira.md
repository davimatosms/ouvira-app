# Ouvira — Transcrição e resumo de reuniões em PT-BR (100% free tier)

> Nome: **Ouvira** (de "ouvir", mesmo final do Arara: o Arara escreve o que você fala, a Ouvira escuta a reunião por você). Domínios livres em 28/11/2026: ouvira.app e ouvira.app.br.
> **Todas as peças deste documento são gratuitas**, da hospedagem ao app.

## 1. O que é

Plataforma web que transforma reuniões em **transcrição separada por quem falou, resumo, decisões e tarefas**, otimizada pra português brasileiro.

### Fluxo
1. **Quem grava** (dono da conta) captura o áudio da reunião: upload de arquivo, extensão do Chrome ou, futuramente, gravador desktop.
2. O servidor transcreve, identifica os falantes e gera resumo, decisões e tarefas.
3. Tudo fica salvo **no perfil de quem gravou**: transcrição, resumo, decisões, tarefas e os nomes dados aos falantes.
4. **O áudio é apagado depois do processamento** (economiza disco e reduz o risco de LGPD).
5. Opcional: o dono gera um **link compartilhável** com o resumo pros participantes, que não precisam ter conta.
6. Depois, ele pode **perguntar sobre todas as suas reuniões** ("o que ficou decidido sobre o prazo do projeto X?"), com resposta citando a reunião e o trecho.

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
                                │   │     7. apaga o áudio + notifica (SSE/e-mail)│
                                │   ├── Ask (RAG) ──► busca híbrida ──► Groq LLM  │
                                │   └── Share links                               │
                                │ PostgreSQL + pgvector (dados + fila)            │
                                └─────────────────────────────────────────────────┘
```

**Tudo em Java**, sem Python: a transcrição é uma chamada HTTP pra Groq, e a diarização e os embeddings rodam via ONNX dentro da JVM.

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
Implementações: `GroqWhisperStt`, `SherpaOnnxDiarizer`, `GroqLlmClient`. Free tiers mudam sem aviso; com isso, trocar um deles é só uma nova classe.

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
7. **Groq LLM, em partes (map-reduce):** resume blocos de ~10 min e depois junta, gerando JSON com `resumo`, `decisoes[]` e `tarefas[{responsavel, tarefa, prazo}]`, validado com Bean Validation.
8. **Indexação:** chunks por turno de fala (~45 s), embeddings ONNX, gravados no pgvector com `meeting_id, inicio, fim, falantes`.
9. **Finalização:** apaga o áudio, muda o status pra `DONE` e avisa o usuário (SSE na tela ou e-mail).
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
- Sempre filtrada por `user_id`: cada um só pesquisa as próprias reuniões.
- A resposta traz citações clicáveis que abrem a reunião no trecho exato.

---

## 5. Modelo de dados

```
app_user(id, email, name, created_at, monthly_seconds_used)
meeting(id, owner_id, title, source, started_at, duration_s,
        status, language, template, created_at)
speaker(id, meeting_id, label, display_name)
segment(id, meeting_id, speaker_id, start_ms, end_ms, text)
summary(meeting_id, summary_md, decisions_json, model, created_at)
task(id, meeting_id, assignee_text, description, due_date, done)
chunk(id, meeting_id, owner_id, start_ms, end_ms, speaker_ids, text,
      tsv tsvector, embedding vector(384))
share_link(id, meeting_id, token, expires_at, include_transcript)
job(id, meeting_id, step, status, attempts, audio_path, error,
    locked_at, updated_at)
groq_usage(window_start, audio_seconds, requests)
```

---

## 6. Telas da web

- **Minhas reuniões:** lista com status (na fila, processando, pronta), busca e filtros.
- **Reunião:** transcrição com falantes coloridos e renomeáveis; resumo, decisões e tarefas editáveis; botão "Compartilhar".
- **Perguntar:** chat sobre todas as reuniões do usuário, com citações.
- **Tarefas:** todas as tarefas de todas as reuniões, com check de feito.
- **Link compartilhado:** página pública só com o resumo (e a transcrição, se o dono permitir), com "feito com Ouvira" no rodapé.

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

### Paleta da Ouvira: terracota brasileira

| Papel | Cor | Uso |
|---|---|---|
| Primária | `#C2410C` | Botões principais, links, marca |
| Primária escura | `#9A3412` | Hover, texto de destaque sobre o fundo |
| Fundo | `#FAF7F2` | Fundo das páginas (off-white quente) |
| Superfície | `#FFFFFF` | Cards, painéis |
| Texto | `#1C1917` | Texto principal |
| Texto secundário | `#57534E` | Legendas, metadados |
| Borda | `#E7E1D8` | Divisórias, contornos |
| Sucesso / tarefa feita | `#15803D` | Check de tarefas, confirmações |

**Por quê:** diferencia de todos os concorrentes, é brasileira e humana (barro, tijolo), combina com "ouvir", e o fundo off-white cansa menos em transcrições longas.

**Contraste (WCAG):**
- Texto branco sobre a primária: 5,18:1 (AA)
- Texto sobre o fundo: 16,37:1 · texto secundário sobre o fundo: 7,14:1
- Primária escura sobre o fundo: 6,84:1 (usar esta, e não a primária, pra texto pequeno colorido)

### Cores dos falantes (transcrição)
Seis cores pra diferenciar quem fala, todas com contraste ≥ 4,5:1 sobre o fundo:

| Falante | Cor |
|---|---|
| 1 | `#C2410C` terracota |
| 2 | `#0F766E` verde-petróleo |
| 3 | `#7C3AED` violeta |
| 4 | `#B45309` âmbar |
| 5 | `#2563EB` azul |
| 6 | `#BE185D` magenta |

A partir do 7º falante, repetir a sequência com um marcador extra (ícone ou inicial).

### Ícone do app

**Referência de estilo:** `referencias/icone-referencia.png` ("Check Fresher App", de @ilishandreev, design30club). Serve só como inspiração de estilo; o personagem da Ouvira precisa ser original.

![Referência de ícone](referencias/icone-referencia.png)

**O que pegar da referência:**
- **Mascote fofo e simples** como protagonista do ícone, em vez de letra ou símbolo abstrato.
- **Visual 3D suave:** corpo com bordas desfocadas e sombreado macio, quase de pelúcia, sem contorno duro.
- **Um gesto que conta o que o app faz:** na referência, a lupa diante do olho = "checar". Na Ouvira, o gesto é **ouvir**.
- **Paleta mínima:** personagem quase monocromático (preto/grafite) sobre fundo claro, com **um único toque de cor**. Na referência é um brilho laranja na lupa; na Ouvira, a terracota `#C2410C`.
- **Expressão com personalidade:** um olho aberto e outro piscando, mais traços de "movimento" ao lado (as três linhas acima da lupa).
- **Formato de app:** quadrado com cantos bem arredondados (squircle), fundo branco ou off-white `#FAF7F2`, com bastante espaço em volta do personagem.

**Ideias de gesto pra Ouvira (escolher uma):**
1. **Mão em concha atrás da orelha**, inclinado para o lado, como quem diz "hã? fala de novo", com os traços de som saindo em terracota. É a tradução mais direta de "ouvir".
2. **Orelha grande desproporcional**, com um brilho terracota dentro, como se estivesse captando o som.
3. **Fone de ouvido terracota** num personagem grafite. O fone é o único elemento colorido.

**Cuidados:**
- Não copiar o personagem da referência (formato de gato, lupa, pose); criar um mascote próprio.
- Testar em tamanho pequeno (32 px, favicon e barra de tarefas): o gesto ainda precisa ser reconhecível.
- Ter também uma versão sem o efeito 3D (plana) pra favicon, extensão do Chrome e materiais impressos.
- O mascote pode virar personagem da marca: aparecer nas telas vazias, nos estados de carregamento ("ouvindo sua reunião...") e no rodapé do link compartilhado.

### Mais referências de ícone

Também são só inspiração de estilo: nada de copiar personagem, silhueta ou pose.

**Referência 2: mascote "fantasma" em manchas** (`referencias/icone-referencia-2-fantasma.png`, "Logo concept")

![Referência 2: fantasma em manchas](referencias/icone-referencia-2-fantasma.png)

- **Forma única e simples:** uma bolha com só dois olhinhos ovais, sem boca e sem braços. Lê bem em qualquer tamanho.
- **Movimento na borda:** a parte de trás se desfaz em respingos e gotinhas, sugerindo velocidade. Na Ouvira, essa borda poderia virar **ondas de som** ou "ecos" saindo do corpo.
- **Duas versões do mesmo desenho:** sólido preto sobre fundo claro e iridescente (tons pastel) sobre fundo preto. É um bom modelo pra versão clara e escura do ícone.
- **Sombra deslocada** atrás do corpo, em cinza, dando profundidade sem gradiente pesado.

**Referência 3: família de mascotes em squircle** (`referencias/icone-referencia-3-mascotes.png`)

![Referência 3: família de mascotes](referencias/icone-referencia-3-mascotes.png)

- **O personagem preenche o ícone** e às vezes vaza pela borda (coelho, cozinheiro). Fica mais impactante que um mascote pequeno no meio.
- **Fundo em gradiente vivo** (lilás, rosa, laranja, vermelho) com brilho interno suave no squircle. Na Ouvira, seria um gradiente terracota (`#C2410C` → `#EA580C`) ou o off-white quente.
- **Olhos fazem toda a expressão:** ovais brancos, sonolentos, meia-lua ou um olho só. Quase não há outros detalhes.
- **Silhuetas fortes e reconhecíveis** (orelhas, chapéu, chama) com acabamento 3D macio: brilho no topo e sombra interna.
- Mostra que dá pra ter uma **família de ícones** com o mesmo estilo: útil se a Ouvira e o Arara forem "apps irmãos".

**Ideias que saem dessas referências:**
- Simplificar o mascote atual: tirar a boca e deixar a expressão só nos olhos.
- Testar uma versão em que o personagem ocupa quase todo o squircle, sobre fundo terracota.
- Trocar os respingos da referência 2 por ondas de som "desfazendo" a borda do corpo.

### Primeira versão do ícone (28/11/2026)

- `icone/ouvira-icone.svg`: mascote em gota, grafite com sombreado de pelúcia, mão em concha atrás da orelha, um olho aberto e outro piscando, brilho e ondas de som em terracota.
- `icone/ouvira-icone-plano.svg`: versão plana pra favicon, extensão e impressos (testada em 32 px).

### Variações a partir das referências 2 e 3 (28/11/2026)

Quadro com as quatro opções lado a lado: `icone/ouvira-icones-comparacao.svg`.

| # | Arquivo | Ideia |
|---|---|---|
| 1 | `icone/ouvira-icone.svg` | Orelha (v1): mão em concha atrás da orelha, olho piscando |
| 2 | `icone/ouvira-icone-v2-eco-claro.svg` | Eco claro: bolha grafite só com dois olhos; a borda de trás vira ondas de som terracota, com sombra deslocada |
| 3 | `icone/ouvira-icone-v2-eco-escuro.svg` | Eco escuro: o mesmo desenho sobre fundo grafite, corpo em gradiente quente (branco → pêssego), ondas em `#EA580C` |
| 4 | `icone/ouvira-icone-v3-cheio.svg` | Cheio terracota: personagem grafite ocupa o squircle e vaza pela borda de baixo, orelha grande com interior pêssego, fundo em gradiente terracota |

As opções 2 e 3 formam o par claro/escuro do mesmo ícone.

### Refinos da opção 4 "Cheio terracota" (28/11/2026)

A opção 4 foi a escolhida como direção. Os refinos têm a mesma base: fundo em gradiente terracota (`#FB923C` → `#EA580C` → `#C2410C`) com brilho no canto, borda interna clara, personagem grafite em formato de gota que vaza pela borda de baixo, com brilho no topo e sombra suave. "Ouvir" deixou de ser obrigatório: cada versão conta uma parte diferente do produto.

Quadro: `icone/ouvira-icones-v4-comparacao.svg`.

| Versão | Arquivo | Ideia |
|---|---|---|
| A · Atento | `icone/ouvira-icone-v4a-atento.svg` | Orelha integrada à cabeça, olhar de canto e duas ondas creme: escutar |
| B · Fone | `icone/ouvira-icone-v4b-fone.svg` | Fone de ouvido creme e olhos fechados de quem curte o som: escutar com calma |
| C · Anotador | `icone/ouvira-icone-v4c-anotador.svg` | Olhar tranquilo e um balão creme com linhas terracota: transcrição e resumo |
| D · Espiando | `icone/ouvira-icone-v4d-espiando.svg` | Só o topo da cabeça aparece, olhos para cima e "..." de quem está processando |

### Mascote: lobo-guará (28/11/2026)

Os refinos da opção 4 ficaram simples demais: um boneco redondo que não representava nada. O mascote passa a ser um **lobo-guará**:
- **É brasileiro** (está na nota de R$ 200) e forma uma família de bichos brasileiros com o Arara, que usa a arara.
- **Tem orelhas enormes:** é o bicho que "escuta tudo", e é exatamente o que a Ouvira faz.
- **Já tem as cores da marca:** pelagem laranja-terracota, crina e focinho pretos, garganta e interior das orelhas brancos.

Primeira versão, em dois fundos: `icone/ouvira-icone-guara-claro.svg` e `icone/ouvira-icone-guara-escuro.svg` (quadro: `icone/ouvira-icones-guara-comparacao.svg`). Gerador: `icone/gerador/guara.py`.

### Ícone escolhido: lobo-guará 3D (28/11/2026)

![Ícone da Ouvira](icone/ouvira-icone-guara-gemini.png)

`icone/ouvira-icone-guara-gemini.png` (1024×1024), gerado com o prompt de `icone/prompt-ia.md`. É um filhote de lobo-guará em 3D macio: orelhonas com interior creme e pontas pretas, olhos grandes e brilhantes, focinho preto e bochechas brancas, sobre off-white quente. Continua legível em 32 px.

O que falta pra usar em produção:
- ~~Cantos e tamanhos~~: feito em `icone/exportado/` (versão quadrada sem cantos, versão com cantos transparentes, favicon.ico, 16 a 512 px, apple-touch e maskable). Ver `icone/exportado/LEIA-ME.md`.
- **Versão plana:** vetorizar uma versão simplificada pra favicon de 16 px, extensão do Chrome e impressos.
- **Maskable:** as pontas das orelhas saem da zona segura de 80%; se o recorte em círculo do Android cortar demais, gerar uma versão com o guará menor.

### Pendências
- Definir a versão de modo escuro da paleta.
- Ver se o Arara tem paleta própria pra aproximar as duas marcas.
- Tipografia e logotipo (nome escrito).
- Preparar o ícone escolhido pra produção (versão sem cantos, versão plana e tamanhos).

---

## 8. Roadmap

### MVP (v0.1)
- [ ] VM Oracle + docker-compose (Caddy, Postgres, Spring Boot) + deploy via GitHub Actions
- [ ] Login com Google ou código por e-mail
- [ ] Upload de arquivo → transcrição (Groq) → diarização (sherpa-onnx) → tela da reunião
- [ ] Renomear falantes
- [ ] Resumo, decisões e tarefas (Groq LLM)
- [ ] Apagar áudio após processar
- [ ] Controle de cota da Groq na fila

### v0.2
- [ ] Link compartilhável do resumo
- [ ] Extensão do Chrome gravando a aba do Meet/Teams
- [ ] Perguntas sobre todas as reuniões (RAG com citações)
- [ ] Tela consolidada de tarefas
- [ ] Templates por tipo de reunião

### v0.3+
- [ ] Gravador desktop (mic e sistema em trilhas separadas, o que melhora muito a diarização)
- [ ] Opção de manter o áudio por alguns dias (player sincronizado com a transcrição)
- [ ] Integração com o Arara (mesma família de apps)

---

## 9. Limites e cuidados

- **Capacidade total ~8 h de áudio por dia** (somando todos os usuários), por causa do limite da Groq. Dá pra beta e primeiros usuários.
- **Diarização na CPU** é mais lenta e um pouco menos precisa que soluções com GPU.
- **Free tiers mudam sem aviso:** a Oracle cortou o dela pela metade em 2026. As interfaces da seção 3 existem pra isso.
- **Disponibilidade da VM ARM:** às vezes a Oracle fica sem capacidade na região; pode ser preciso tentar mais de uma vez.
- **LGPD:** política de privacidade, termos de uso, áudio apagado por padrão, exclusão de conta e dados, e nada usado pra treinar modelos.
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
