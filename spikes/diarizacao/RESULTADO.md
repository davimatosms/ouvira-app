# Spike de diarização (sherpa-onnx na JVM)

**Veredito: viável.** sherpa-onnx roda na JVM 21, na CPU, com a API Java oficial (`OfflineSpeakerDiarization`). Em ~2 min de áudio sintético PT-BR: ~88% do tempo no falante certo (DER ~13%), fator de tempo real **0,04 a 0,06** com 1 a 2 threads e **menos de 450 MB de RSS**.

**Medição de carga (01/12/2026, seção abaixo): cabe na VM de 2 OCPU / 12 GB.** Reuniões de 5 a 120 min, pelo spike e pelo caminho real do `api/` (`SherpaDiarizer`): RTF **~0,07 com 1 thread** no Apple M5, que **não melhora com 2 ou 4 threads** (só gasta 2x ou 4x a CPU); RSS de **~950 MB para 1 h e ~1,7 GB para 2 h** (limite do pipeline), heap Java ~225 MB por hora de áudio. Config recomendada: **1 thread**, heap limitada em **`-Xmx1536m`** (o padrão atual do compose também cabe). Estimativa na Ampere A1: RTF 0,2 a 0,35, ou seja 12 a 21 min de diarização por hora de áudio e **~70 a 120 h de áudio por dia**, muito acima do teto da Groq (8 h/dia). Falta confirmar na VM de verdade (Linux ARM64) e com reunião real.

## Medição de carga em ARM64 (01/12/2026)

### Método
- **Máquina:** Apple M5 (arm64; 4 núcleos de desempenho + 6 de eficiência, 16 GB), macOS, Java 21.0.13 Temurin arm64, sherpa-onnx 2.0.3, pyannote-3.0 + CAM++ (o par recomendado), número de falantes automático (limiar 0,5). Serve só de aproximação da Ampere A1 (ver riscos).
- **Áudio:** `GerarLongo` gera uma reunião sintética de 60 min com o `say` do macOS: 4 vozes pt-BR (Luciana, Grandpa, Flo, Rocko), 312 falas montadas de fragmentos aleatórios (15% curtas, tipo "Ok."), velocidade da voz variando, pausas de 0,2 a 1,2 s e ruído de fundo leve (~-60 dBFS). 5 e 30 min são prefixos do mesmo áudio (`Cortar`); 120 min é o de 60 min repetido duas vezes (para medir memória no limite `MAX_DURATION_SEC` do pipeline). Os áudios ficam em `longo/` (fora do git).
- **Dois caminhos:** `Diarizar` (o spike) e `BenchApi` (`src-api/`), que chama o `SherpaDiarizer` do `api/` como o pipeline chama, carregando os jars por reflexão de `libs/`.
- **Medidas:** `/usr/bin/time -l` dá tempo de parede, CPU (user+sys sobre o tempo de parede) e RSS máximo do processo (JVM + memória nativa do ONNX Runtime). Heap: pico dos pools de heap (`MemoryPoolMXBean`). RTF = tempo de `process()` / duração do áudio. Uma rodada por configuração, máquina sem outra carga pesada; variação entre rodadas iguais ficou em ~10%.
- **Script:** `./rodar-carga.sh [xmx] [duracoes] [threads]` (também roda em Linux ARM64, com o jar nativo `linux-aarch64`). Saída bruta: `dados/carga-1g.txt` e `dados/carga-120min.txt`.

### Números (caminho do `api/`, `-Xmx1g`; o spike deu o mesmo dentro de ~10%)
| Áudio | Threads | Tempo | RTF | CPU | RSS máx | Heap pico | Acurácia / DER | Falantes |
|---|---|---|---|---|---|---|---|---|
| 5 min | 1 | 23,5 s | 0,078 | 96% | 292 MB | 24 MB | 95,7% / 4,6% | 4 |
| 5 min | 2 | 20,5 s | 0,068 | 192% | 225 MB | 23 MB | igual | 4 |
| 5 min | 4 | 20,0 s | 0,067 | 373% | 255 MB | 24 MB | igual | 4 |
| 30 min | 1 | 122 s | 0,068 | 99% | 558 MB | 115 MB | 94,2% / 6,4% | 4 |
| 30 min | 2 | 105 s | 0,058 | 198% | 567 MB | 115 MB | igual | 4 |
| 30 min | 4 | 111 s | 0,062 | 392% | 561 MB | 115 MB | igual | 4 |
| 60 min | 1 | 230 s | 0,064 | 99% | 946 MB | 224 MB | 94,5% / 6,0% | 6 |
| 60 min | 2 | 249 s | 0,069 | 195% | 945 MB | 224 MB | igual | 6 |
| 60 min | 4 | 255 s | 0,071 | 389% | 949 MB | 224 MB | igual | 6 |
| 60 min, `-Xmx256m` | 1 | 259 s | 0,072 | 99% | 906 MB | 224 MB | igual | 6 |
| 120 min, `-Xmx512m` | 1 | 532 s | 0,074 | 99% | 1718 MB | 444 MB | 93,2% / 7,4% | 6 |

Spike (`Diarizar`), para comparar: 60 min com 1/2/4 threads = 261/227/244 s, RSS ~920 a 940 MB; 120 min com 1 thread = 493 s, RSS 1492 MB.

### O que os números dizem
- **Threads não aceleram.** Com 2 e 4 threads o tempo de parede fica igual (±10%, dentro do ruído) e a CPU sobe para 2x e 4x: o ONNX Runtime ocupa os núcleos sem ganho (os modelos são pequenos e o trabalho é sequencial, janela a janela). **1 thread é a melhor config**, e deixa a outra OCPU livre para a API, o Postgres e o ffmpeg. Já é o padrão no `api/` (`ouvira.diarization.threads`, env `OUVIRA_DIARIZATION_THREADS`, mudado de 2 para 1 neste PR).
- **Tempo é linear** na duração: RTF entre 0,064 e 0,078 de 5 a 120 min. 1 h de áudio = ~4 min no M5.
- **Memória cresce linear**, ~700 MB de nativo + ~225 MB de heap por hora de áudio, mais ~200 MB fixos. A heap é quase toda o `float[]` do áudio (16 kHz × 4 bytes = 230 MB/h), então o mínimo é ~256 MB por hora de áudio; `-Xmx256m` passou com 1 h, `-Xmx512m` com 2 h. O resto é memória nativa (fora do `-Xmx`).
- **Acurácia** se manteve com áudio longo (94 a 96%, DER 5 a 7%); em 60 e 120 min apareceram 6 falantes para 4 reais (dois clusters pequenos extras), o que a UI resolve com "juntar falantes".

### Veredito para a VM (2 OCPU / 12 GB)
- **Cabe.** No pior caso (reunião de 2 h) a diarização usa ~1,7 GB de RSS e 1 núcleo. O `infra/docker-compose.prod.yml` dá à API `mem_limit: 6g` e `cpus: 1.5`, com `-XX:MaxRAMPercentage=60` (heap até 3,6 GB): heap + 1,3 GB nativo + Spring fica abaixo de 6 GB. Com `cpus: 1.5`, 2 threads ainda seriam estranguladas pela cota do Docker; mais um motivo para 1 thread.
- **Config recomendada:** `OUVIRA_DIARIZATION_THREADS=1` (padrão) e `JAVA_OPTS="-Xmx1536m -XX:+ExitOnOutOfMemoryError"` no `.env`. Limitar a heap evita que ela cresça até 3,6 GB e garante espaço para o nativo do ONNX Runtime; 1,5 GB cobre o áudio de 2 h (~460 MB) mais a API. Com isso o `API_MEM_LIMIT` poderia cair para ~3 GB, se o Postgres precisar de mais. Não mudei o compose: o padrão atual também cabe.
- **Tempo estimado na Ampere A1:** um núcleo Neoverse N1 (3 GHz) costuma ser 3 a 5 vezes mais lento que um núcleo de desempenho do M5 em carga de inferência de CPU. RTF esperado **0,2 a 0,35**: 1 h de áudio em **12 a 21 min**, 2 h em 25 a 45 min.
- **Horas de áudio por dia:** com 1 job por vez, 24 h / 0,2 a 0,35 = **~70 a 120 h de áudio por dia** só de diarização (o resto do pipeline é Groq, rede e ffmpeg). O gargalo é a cota da Groq (`whisper-large-v3`: 7.200 s de áudio por hora, 28.800 s por dia = **8 h de áudio por dia**, compartilhado por todos), não a VM.
- Referência VM 4 OCPU / 24 GB (o tamanho antigo do Always Free): não muda nada na diarização (não escala com threads); só sobra mais para o Postgres.

### Riscos (Apple Silicon vs. Ampere A1)
- **Velocidade por núcleo:** o M5 é bem mais rápido por núcleo e tem caches muito maiores. O fator 3 a 5x é estimativa; precisa medir (`./rodar-carga.sh 1536m "5min 60min" "1 2"` na VM, copiando `longo/` para lá).
- **Escala com threads pode ser diferente:** os núcleos do M5 são heterogêneos (P + E) e o macOS escolhe onde rodar; na Ampere os núcleos são iguais. É possível que 2 threads ajudem lá; vale medir 1 e 2 na VM antes de fixar.
- **Biblioteca nativa:** aqui rodou `osx-aarch64` (ONNX Runtime para macOS); na VM é o `linux-aarch64` do mesmo release, compilado com outro compilador e alocador (glibc). A memória nativa pode variar; a imagem Docker multi-arch (`api/Dockerfile`) já baixa o jar certo, mas **não testei a imagem ARM** (sem Docker nesta máquina).
- **Áudio sintético:** voz limpa e regular; reunião real tem ruído, sobreposição e falas mais curtas, o que muda a acurácia (o tempo e a memória dependem da duração, não do conteúdo, então devem valer).
- **Ruído de medição:** uma rodada por configuração, ~10% de variação.

## Versões e modelos
- sherpa-onnx **v2.0.3** (release oficial): https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.3
- Segmentação: `sherpa-onnx-pyannote-segmentation-3-0` (tar.bz2, ~6 MB): https://github.com/k2-fsa/sherpa-onnx/releases/download/speaker-segmentation-models/sherpa-onnx-pyannote-segmentation-3-0.tar.bz2
- Embeddings testados (todos de https://github.com/k2-fsa/sherpa-onnx/releases/tag/speaker-recongition-models, sim, com o typo "recongition"):
  - `3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx` (28 MB, CAM++ zh+en) **recomendado**
  - `3dspeaker_speech_eres2net_sv_en_voxceleb_16k.onnx` (26 MB)
  - `wespeaker_en_voxceleb_resnet34_LM.onnx` (27 MB)
  - `nemo_en_titanet_small.onnx` (40 MB)
- Nenhum é treinado em PT-BR; todos são zh/en (VoxCeleb é multilíngue na prática). Mesmo assim funcionaram.
- Os modelos não estão no git (`baixar-modelos.sh` baixa tudo, incluindo os jars).

## Integração no Spring Boot
Os artefatos **não estão no Maven Central** (busquei `com.k2fsa`; só existe um AAR de terceiros para Android, que não serve). O caminho oficial são os jars do release do GitHub:
- Java API (sem nativo): https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3/sherpa-onnx-jvm-2.0.3.jar (pacote `com.k2fsa.sherpa.onnx`)
- Nativo macOS arm64 (dev): `.../v2.0.3/sherpa-onnx-native-lib-osx-aarch64-2.0.3.jar`
- Nativo **linux-aarch64 (VM)**: https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3/sherpa-onnx-native-lib-linux-aarch64-2.0.3.jar. Contém `sherpa-onnx/native/linux-aarch64/libsherpa-onnx-jni.so` e `libonnxruntime.so` (ARM64, CPU).
- Alternativa: `sherpa-onnx-v2.0.3-linux-aarch64-jni.tar.bz2` (as mesmas .so soltas, para `-Djava.library.path`).
- Outros: `-linux-x64-`, `-osx-x64-`, `-win-x64-`.

Carregamento: basta ter o jar da API e o jar nativo **no classpath**. `LibraryLoader` (auto-load) extrai a lib do jar (`sherpa-onnx/native/<os>-<arch>/`) e carrega sozinho; não precisei de `System.load` nem de `java.library.path`. Funcionou com `java -cp`. `LibraryLoader.setAutoLoadEnabled(false)` desliga isso, se quisermos carregar à mão.

No Maven do `api/`: baixar os jars no build (ou colocar em `api/libs/`) e declarar como `system` scope, ou instalar num repositório local com `mvn install:install-file`; a segunda é melhor para o `spring-boot:repackage` incluir no fat jar. Em produção, as duas dependências do jar nativo (linux-aarch64 e osx-aarch64) podem ser perfis Maven. **Não testei** o fat jar do Spring Boot (jars aninhados): se a extração falhar lá, plano simples é descompactar a .so para `/opt/sherpa` na imagem Docker e usar `-Djava.library.path`. A imagem precisa ser glibc (ex.: `eclipse-temurin:21-jre` em Ubuntu), não Alpine.

Config usada (API Java v2.0.3): `OfflineSpeakerDiarizationConfig.Builder` com `setSegmentation(...Pyannote.setModel(model.onnx)...setNumThreads)`, `setEmbedding(SpeakerEmbeddingExtractorConfig.setModel/setNumThreads)`, `setClustering(FastClusteringConfig.setNumClusters(n) ou setThreshold(t))`, `setMinDurationOn(0.2f)`, `setMinDurationOff(0.5f)`. `process(float[])` devolve `OfflineSpeakerDiarizationSegment[]` (start, end, speaker). Entrada: **16 kHz mono float**; `WaveReader` só lê WAV, então o áudio de produção (webm/mp3/m4a) precisa passar por `ffmpeg -ar 16000 -ac 1` antes.

## Teste
Reunião sintética de 119,4 s, 3 vozes pt-BR do `say` do macOS, 18 falas alternadas (inclui "Ok.", "Beleza.", "Fechado."), pausas de 0,25 a 0,75 s, gabarito exato por construção. Métrica: quadros de 10 ms, melhor mapeamento de rótulos (busca exaustiva), acurácia = % do tempo de fala do gabarito com o falante certo; DER = (perdido + falso alarme + confusão) / fala do gabarito. Máquina: Mac arm64 (Apple Silicon), muito mais rápido que a Ampere A1; ver ressalva abaixo.

### Áudio B (Luciana, Grandpa, Flo; vozes bem distintas) — o relevante
| Embedding | falantes | threads | acurácia | DER | RTF | RSS máx |
|---|---|---|---|---|---|---|
| CAM++ zh+en | 3 (fixo) | 1 / 2 | 88,5% | 13,1% | 0,060 / 0,045 | 273 MB |
| CAM++ zh+en | auto, limiar 0,5 (3 detectados) | 1 / 2 | 88,5% | 13,1% | 0,070 / 0,052 | 273 MB |
| CAM++ zh+en | auto 0,7 (2 detectados) | 1 / 2 | 63,5% | 38,1% | ~0,059 / 0,043 | 275 MB |
| CAM++ zh+en | auto 0,3 (6 detectados) | 1 / 2 | 79,4% | 22,1% | ~0,059 / 0,041 | 275 MB |
| ERes2Net en | 3 (fixo) | 1 / 2 | 88,5% | 13,1% | 0,135 / 0,097 | 430 MB |
| ERes2Net en | auto 0,5 / 0,7 (3) | 1 / 2 | 88,5% | 13,1% | 0,138 / 0,108 | 430 MB |
| WeSpeaker ResNet34 | 3 (fixo) | 1 / 2 | 87,9% | 13,7% | 0,130 / 0,098 | 244 MB |
| WeSpeaker ResNet34 | auto 0,5 (2) / 0,7 (1) / 0,3 (4) | 1 / 2 | 64,0% / 37,5% / 86,3% | | ~0,13 / ~0,095 | 244 MB |
| TitaNet small | 3 (fixo) | 1 / 2 | 87,8% | 13,8% | 0,045 / 0,042 | 435 MB |
| TitaNet small | auto 0,5 (3) / 0,7 (2) / 0,3 (5) | 1 / 2 | 87,8% / 63,5% / 85,3% | | ~0,045 / 0,041 | 436 MB |

Dados brutos: `out/resultados-audio2.txt` (o `rodar.sh` regenera). O erro restante (DER 13%: ~4% perdido, ~2% falso alarme, ~7% confusão) vem de falas curtas coladas na fala anterior do mesmo falante ("Fechado." foi para o falante errado; "Ok." e "Beleza." saíram certos).

### Áudio A (Luciana, Eddy, Reed; vozes parecidas) — pior caso
Eddy e Reed (vozes "Português (Brasil)" do macOS) soam muito parecidos: todos os modelos juntaram os dois, ficando em ~68% (DER ~33%), até com número de falantes fixo em 3 (só TitaNet e WeSpeaker separaram em 3 clusters, sem ganho: 67 a 70%). Dados em `out/resultados-audio1.txt`. Vale como alerta: falantes com timbre parecido (duas vozes masculinas de mesma faixa) é o ponto fraco.

### Conclusões dos números
- **Número de falantes conhecido** é sempre melhor ou igual. Na UI, deixar o usuário informar "quantas pessoas?" (opcional) vale a pena.
- **Limiar automático é frágil**: 0,5 acertou o 3 com CAM++, ERes2Net e TitaNet, mas errou com WeSpeaker; 0,7 junta falantes; 0,3 fragmenta (5 a 7). Sensível a modelo e ao áudio. Recomendo CAM++ com limiar ~0,5 como padrão e permitir ajuste. Com 0,3 há excesso de falantes, que o usuário pode juntar na revisão (a UI já planeja renomear falantes).
- **Threads**: 2 threads ganham ~25 a 30% de tempo sobre 1 (RTF 0,060 para 0,045 no CAM++). Pouco escalável porque a segmentação domina um dos estágios.
- **Memória**: RSS do processo todo (JVM incluída) 240 a 440 MB. Mais que o "~1 GB" do orçamento da seção 3 do `ouvira.md`, sobra folga. Heap Java usada foi irrelevante (~12 MB; a memória é nativa do ONNX Runtime). Áudio longo: ver "Medição de carga" (~950 MB para 1 h).
- **RTF no ARM da Oracle**: 0,04 a 0,06 no M-series significa uma ordem de grandeza de folga. O Ampere A1 é bem mais lento por núcleo; mesmo se for 3 a 5 vezes pior, uma reunião de 1 h ficaria em ~10 a 20 min. Aceitável, mas **precisa ser medido na VM** (primeira tarefa da integração). CAM++ e TitaNet são os modelos mais rápidos (RTF ~0,045); ERes2Net e WeSpeaker são ~3x mais lentos sem ganho de acurácia.

## Limitações
- Voz sintética é mais limpa e regular que reunião real: sem ruído, eco, sala, microfone ruim, interrupções. Esperar números piores com áudio real.
- **Sobreposição de falas** não foi testada (o gabarito não tem). Pyannote 3.0 detecta fala sobreposta, mas o `process()` devolve segmentos que podem se sobrepor no tempo (visto no teste: [42.54,43.48] e [43.06,49.04]); o pipeline de alinhamento com a transcrição precisa tolerar isso.
- Nenhum modelo é específico de PT-BR; só 3 vozes e 1 reunião de 2 min.
- Não rodei em Linux ARM64: só verifiquei que o jar nativo tem `libsherpa-onnx-jni.so` e `libonnxruntime.so` para `linux-aarch64`.
- Fat jar do Spring Boot não testado (ver acima).
- Falas curtas ("ok", "beleza") ficam bem, mas foram só 3 exemplos.
- O DER usa a fala do gabarito como referência, sem margem de tolerância nas fronteiras (padrão seria 250 ms), então está um pouco pessimista.

## Plano B (se a VM ou áudio real derrubarem)
1. Trocar o embedding (a troca é só o caminho do `.onnx`): TitaNet small ou os modelos maiores de 3D-Speaker (`eres2net_large`, `campplus_sv_zh_en`). Ou trocar a segmentação por `sherpa-onnx-reverb-diarization-v1`/`v2`, também nos releases oficiais.
2. Diarização heurística por canal, se a extensão (v0.2) capturar áudio da aba e do microfone separados: dois canais já dão "eu" vs. "outros" sem modelo.
3. API gratuita só se for free tier e sem treinar em nossos dados; **Gemini gratuito está proibido**. Não avaliei nenhuma; antes de adotar, ler os termos de uso de cada fornecedor.

## Reproduzir
```
./baixar-modelos.sh
javac -cp libs/sherpa-onnx-jvm-2.0.3.jar -d out src/*.java
java -cp out GerarAudio Luciana "Grandpa (Português (Brasil))" "Flo (Português (Brasil))" audio2   # gera audio2/
./rodar.sh audio2/reuniao.wav audio2/gabarito.tsv
```
(`GerarAudio` sem argumentos gera o áudio A em `audio/`.)

Carga (5/30/60 min, ver "Medição de carga"; o cabeçalho de `rodar-carga.sh` lista a preparação completa):
```
java -cp out GerarLongo 61 longo/60min && java -cp out Cortar longo/60min 60 longo/60min
java -cp out Cortar longo/60min 5 longo/5min && java -cp out Cortar longo/60min 30 longo/30min
./rodar-carga.sh 1g "5min 30min 60min" "1 2 4"
```

## Esboço: `SherpaOnnxDiarizer`
```java
@Component
public class SherpaOnnxDiarizer implements Diarizer {
    private final OfflineSpeakerDiarizationConfig config;

    public SherpaOnnxDiarizer(@Value("${ouvira.diarizer.models-dir}") String dir,
                              @Value("${ouvira.diarizer.threads:1}") int threads,
                              @Value("${ouvira.diarizer.threshold:0.5}") float threshold) {
        this.config = build(dir, threads, -1, threshold);
    }

    @Override
    public List<SpeakerSegment> diarize(Path audio) {            // WAV 16 kHz mono (convertido antes por ffmpeg)
        return diarize(audio, null);
    }

    public List<SpeakerSegment> diarize(Path audio, Integer numSpeakers) {
        var cfg = numSpeakers == null ? config : build(dir, threads, numSpeakers, threshold);
        var sd = new OfflineSpeakerDiarization(cfg);             // ~0,7 s para carregar; instanciar por job
        try {
            float[] x = new WaveReader(audio.toString()).getSamples();
            var out = new ArrayList<SpeakerSegment>();
            for (var s : sd.process(x))
                out.add(new SpeakerSegment(s.getStart(), s.getEnd(), "SPEAKER_" + s.getSpeaker()));
            out.sort(Comparator.comparingDouble(SpeakerSegment::start));
            return out;
        } finally {
            sd.release();                                        // libera memória nativa
        }
    }

    private static OfflineSpeakerDiarizationConfig build(String dir, int threads, int n, float thr) {
        return new OfflineSpeakerDiarizationConfig.Builder()
            .setSegmentation(new OfflineSpeakerSegmentationModelConfig.Builder()
                .setPyannote(new OfflineSpeakerSegmentationPyannoteModelConfig.Builder()
                    .setModel(dir + "/sherpa-onnx-pyannote-segmentation-3-0/model.onnx").build())
                .setNumThreads(threads).build())
            .setEmbedding(new SpeakerEmbeddingExtractorConfig.Builder()
                .setModel(dir + "/3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx")
                .setNumThreads(threads).build())
            .setClustering(new FastClusteringConfig.Builder().setNumClusters(n).setThreshold(thr).build())
            .setMinDurationOn(0.2f).setMinDurationOff(0.5f).build();
    }
}
```
(Como a fila roda um job por vez, não há concorrência; se houver, proteger `process` com lock.)
