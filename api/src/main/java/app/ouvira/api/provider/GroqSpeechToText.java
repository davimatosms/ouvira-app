package app.ouvira.api.provider;

import app.ouvira.api.exception.RateLimitedException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.io.FileSystemResource;
import app.ouvira.api.service.GroqQuotaService;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Whisper na Groq. Só existe com {@code ouvira.groq.api-key} preenchida (env GROQ_API_KEY). */
@Component
@ConditionalOnExpression("'${ouvira.groq.api-key:}' != ''")
public class GroqSpeechToText implements SpeechToText {

    private static final Logger log = LoggerFactory.getLogger(GroqSpeechToText.class);

    static final int MAX_ATTEMPTS = 3;
    /** Esperas maiores que isso não são feitas aqui: a exceção devolve o job para a fila. */
    static final long MAX_INLINE_WAIT_SEC = 60;
    static final long OVERLAP_MS = 2000;
    /**
     * Contexto em português, com acentos e pontuação, mandado como {@code prompt} ao Whisper. Sem ele, o modelo às vezes
     * cai num modo sem pontuação e corta palavras no primeiro acento ("or" no lugar de "orçamento?"). O prompt só
     * orienta o estilo da escrita; o texto não aparece na transcrição.
     */
    /**
     * Só estilo, nunca assunto: o Whisper trata o prompt como texto anterior e pode repetir as palavras dele
     * em trechos de silêncio ou áudio ruim. O teste {@code promptEmPortuguesSoTemEstilo} guarda isso.
     */
    static final String PROMPT_PT = "Transcrição de uma reunião em português do Brasil, com acentuação e pontuação corretas.";

    /**
     * Pedaços já transcritos ficam na memória por este tempo. Assim, quando a Groq recusa um pedaço no meio e o job
     * volta para a fila, a nova tentativa continua de onde parou e não paga de novo os pedaços que já deram certo.
     * Sem isso, uma reunião maior que a cota de uma hora (1.800 s) nunca terminava.
     */
    static final long CACHE_TTL_MS = 26 * 60 * 60 * 1000L; // passa de uma espera pela cota do dia
    static final int CACHE_MAX = 300;

    record CachedChunk(List<Transcript.Segment> segments, long at) {}

    private final Map<String, CachedChunk> done = new ConcurrentHashMap<>();
    LongSupplier now = System::currentTimeMillis;
    /** Um bloco ao vivo (2 min e a sobreposição). */
    private static final int LIVE_WINDOW_SEC = 122;
    /** Segundo modelo, com cota própria: entra quando o principal recusa (e na frente, ao vivo). Vazio = desligado. */
    private String fallback = "";

    @Value("${ouvira.groq.stt-fallback-model:whisper-large-v3-turbo}")
    void setFallback(String fallback) {
        this.fallback = fallback.equals(model) ? "" : fallback;
    }

    private final Set<Long> forgotten = ConcurrentHashMap.newKeySet();
    private final AtomicLong clears = new AtomicLong();

    @FunctionalInterface
    interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GroqSegment(double start, double end, String text,
                       @com.fasterxml.jackson.annotation.JsonProperty("no_speech_prob") Double noSpeechProb,
                       @com.fasterxml.jackson.annotation.JsonProperty("avg_logprob") Double avgLogprob) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GroqResponse(String text, Double duration, List<GroqSegment> segments, List<GroqWord> words) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GroqWord(String word, double start, double end) {}

    private final RestClient http;
    private final AudioConverter converter;
    private final String model;
    private final Sleeper sleeper;
    private final GroqQuotaService quota;

    @Autowired
    public GroqSpeechToText(AudioConverter converter,
                            @Value("${ouvira.groq.api-key}") String apiKey,
                            @Value("${ouvira.groq.stt-model:whisper-large-v3}") String model,
                            @Value("${ouvira.groq.base-url:https://api.groq.com/openai/v1}") String baseUrl,
                            GroqQuotaService quota) {
        this(RestClient.builder(), converter, apiKey, model, baseUrl, Thread::sleep, quota);
    }

    GroqSpeechToText(RestClient.Builder builder, AudioConverter converter, String apiKey, String model,
                     String baseUrl, Sleeper sleeper, GroqQuotaService quota) {
        this.quota = quota;
        this.http = builder.baseUrl(baseUrl).defaultHeader("Authorization", "Bearer " + apiKey).build();
        this.converter = converter;
        this.model = model;
        this.sleeper = sleeper;
    }

    @Override
    public Transcript transcribe(Path audio, String language) {
        Path tmp = null;
        try {
            tmp = Files.createTempDirectory("ouvira-stt-");
            List<AudioConverter.Chunk> chunks = converter.splitForTranscription(audio, tmp);
            List<List<Transcript.Segment>> parts = new ArrayList<>();
            int reused = 0;
            Long meeting = SttScope.meeting();
            long clearsBefore = clears.get();
            for (int i = 0; i < chunks.size(); i++) {
                AudioConverter.Chunk chunk = chunks.get(i);
                List<String> models = models();
                List<Transcript.Segment> cached = models.stream().map(m -> cached(cacheKey(meeting, chunk, m, language)))
                        .filter(Objects::nonNull).findFirst().orElse(null);
                if (cached != null) {
                    parts.add(cached);
                    reused++;
                    continue;
                }
                Answer answer;
                try {
                    answer = transcribeWithFallback(chunk, language, models);
                } catch (RateLimitedException e) {
                    // os pedaços anteriores estão no cache: a retomada só precisa de cota para o que vem daqui em diante
                    long pending = Math.max(1, converter.durationSec(audio) - chunk.offsetMs() / 1000);
                    throw new RateLimitedException(e.getMessage(), e.getRetryAfterSec(), pending);
                }
                // apagada enquanto transcrevia: não volta para a memória
                if (clears.get() == clearsBefore && (meeting == null || !forgotten.contains(meeting))) remember(cacheKey(meeting, chunk, answer.model(), language), answer.segments());
                parts.add(answer.segments());
            }
            if (reused > 0) {
                log.info("Reaproveitei {} de {} pedaço(s) já transcritos numa tentativa anterior", reused, chunks.size());
            }
            List<Transcript.Segment> merged = merge(chunks, parts);
            String text = String.join(" ", merged.stream().map(Transcript.Segment::text).toList());
            return new Transcript(language, text, merged);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao preparar a transcrição: " + e.getMessage(), e);
        } finally {
            deleteTree(tmp);
        }
    }

    /**
     * Identifica o pedaço pelo conteúdo, não pelo caminho: a reunião ao vivo recorta a sobra num arquivo temporário
     * novo a cada tentativa. Áudios diferentes dão chaves diferentes. Sem conseguir ler o arquivo, não guarda nada.
     */
    private String cacheKey(Long meeting, AudioConverter.Chunk chunk, String model, String language) {
        try (InputStream in = Files.newInputStream(chunk.file())) {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            new DigestInputStream(in, sha).transferTo(OutputStream.nullOutputStream());
            return meeting + "|" + HexFormat.of().formatHex(sha.digest()) + "|" + model + "|" + language;
        } catch (IOException | NoSuchAlgorithmException e) {
            return null;
        }
    }

    private List<Transcript.Segment> cached(String key) {
        if (key == null) return null;
        CachedChunk c = done.get(key);
        if (c == null) return null;
        if (now.getAsLong() - c.at() > CACHE_TTL_MS) {
            done.remove(key);
            return null;
        }
        done.put(key, new CachedChunk(c.segments(), now.getAsLong()));
        return c.segments();
    }

    private void remember(String key, List<Transcript.Segment> segments) {
        if (key == null) return;
        long t = now.getAsLong();
        done.entrySet().removeIf(e -> t - e.getValue().at() > CACHE_TTL_MS);
        while (done.size() >= CACHE_MAX) {
            done.entrySet().stream().min(Comparator.comparingLong(e -> e.getValue().at()))
                    .ifPresent(e -> done.remove(e.getKey()));
        }
        done.put(key, new CachedChunk(List.copyOf(segments), t));
    }

    @EventListener
    void forget(TranscriptsForgotten event) {
        if (event.meetingId() == null) {
            clears.incrementAndGet();
            done.clear();
            return;
        }
        forgotten.add(event.meetingId());
        done.keySet().removeIf(key -> key.startsWith(event.meetingId() + "|"));
    }

    int cachedChunks() {
        return done.size();
    }

    /**
     * Junta os pedaços no tempo do áudio original. Entre dois pedaços vale o ponto médio da sobreposição:
     * o pedaço anterior fica com os trechos que começam antes dele, o seguinte com os demais.
     */
    static List<Transcript.Segment> merge(List<AudioConverter.Chunk> chunks, List<List<Transcript.Segment>> parts) {
        List<Transcript.Segment> out = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            long offset = chunks.get(i).offsetMs();
            long from = i == 0 ? Long.MIN_VALUE : offset + OVERLAP_MS / 2;
            long to = i == chunks.size() - 1 ? Long.MAX_VALUE : chunks.get(i + 1).offsetMs() + OVERLAP_MS / 2;
            for (Transcript.Segment s : parts.get(i)) {
                long start = s.startMs() + offset;
                if (start < from || start >= to) continue;
                Transcript.Segment moved = s.shift(offset);
                out.add(new Transcript.Segment(start, moved.endMs(), s.text().trim(), moved.words()));
            }
        }
        return out;
    }

    private record Answer(String model, List<Transcript.Segment> segments) {}

    /** Modelos na ordem de preferência. Ao vivo só entram os que ainda têm cota fora da reserva das gravadas. */
    private List<String> models() {
        if (fallback.isEmpty()) return List.of(model);
        if (!SttScope.isLive()) return List.of(model, fallback);
        return Stream.of(fallback, model)
                .filter(m -> quota.liveAllowed(m.equals(fallback), LIVE_WINDOW_SEC)).toList();
    }

    /**
     * Recusado por um modelo, o mesmo pedaço vai para o outro. Quem recusou fica de fora até o prazo vencer (e volta a
     * valer assim que vence, mesmo no meio do job). Sem nenhum livre, reagenda pelo prazo mais curto.
     */
    private Answer transcribeWithFallback(AudioConverter.Chunk chunk, String language, List<String> models) {
        Set<String> tried = new HashSet<>(); // uma vez por pedaço: garante que o laço termina
        while (true) {
            String m = models.stream()
                    .filter(x -> !tried.contains(x) && quota.sttBlockedSec(x.equals(fallback)) == 0)
                    .findFirst().orElse(null);
            if (m == null) break;
            tried.add(m);
            try {
                return new Answer(m, transcribeChunk(chunk, m, language));
            } catch (RateLimitedException e) {
                quota.sttModelRefused(m.equals(fallback), e.getRetryAfterSec());
            }
        }
        long wait = quota.sttRetrySec();
        throw new RateLimitedException("Cota da Groq esgotada; tentar de novo em " + wait + " s.", wait);
    }

    private List<Transcript.Segment> transcribeChunk(AudioConverter.Chunk chunk, String model, String language) {
        for (int attempt = 1; ; attempt++) {
            try {
                MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
                form.add("file", new FileSystemResource(chunk.file()));
                form.add("model", model);
                form.add("language", language);
                form.add("response_format", "verbose_json");
                // o tempo por palavra vem no mesmo pedido; sem "segment" os trechos deixariam de vir
                form.add("timestamp_granularities[]", "segment");
                form.add("timestamp_granularities[]", "word");
                form.add("temperature", "0");
                if (language != null && language.toLowerCase(java.util.Locale.ROOT).startsWith("pt")) {
                    form.add("prompt", PROMPT_PT);
                }
                ResponseEntity<GroqResponse> entity = http.post().uri("/audio/transcriptions")
                        .contentType(org.springframework.http.MediaType.MULTIPART_FORM_DATA)
                        .body(form).retrieve().toEntity(GroqResponse.class);
                GroqResponse response = entity.getBody();
                if (model.equals(fallback)) quota.recordTurboAudio(seconds(response), entity.getHeaders());
                else quota.recordAudio(seconds(response), entity.getHeaders());
                if (response == null || response.segments() == null) return List.of();
                // antes do filtro: as palavras dos trechos inventados também estão na lista
                Map<GroqSegment, List<Transcript.Word>> words = WordTimes.bySegment(response.segments(), response.words());
                List<GroqSegment> kept = response.segments().stream()
                        .filter(s -> !WhisperHallucinations.isHallucination(s.text(), s.noSpeechProb(), s.avgLogprob()))
                        .toList();
                if (kept.size() < response.segments().size()) {
                    log.info("Tirei {} trecho(s) inventado(s) pelo Whisper em silêncio", response.segments().size() - kept.size());
                }
                return kept.stream()
                        .map(s -> new Transcript.Segment(Math.round(s.start() * 1000), Math.round(s.end() * 1000), s.text(),
                                words.getOrDefault(s, List.of())))
                        .toList();
            } catch (HttpClientErrorException e) {
                if (!e.getStatusCode().isSameCodeAs(HttpStatusCode.valueOf(429))) throw e;
                long wait = retryAfterSec(e);
                // A mensagem da Groq diz qual limite estourou (ex.: segundos de áudio por hora, com limite e uso).
                log.warn("Groq recusou a transcrição no {} (429, tentar em {} s): {}", model, wait, limitMessage(e.getResponseBodyAsString()));
                if (wait == 0 || attempt >= MAX_ATTEMPTS || wait > MAX_INLINE_WAIT_SEC) {
                    throw new RateLimitedException("Cota da Groq esgotada; tentar de novo em " + wait + " s.", wait);
                }
                log.warn("Groq respondeu 429; esperando {} s (tentativa {}/{})", wait, attempt, MAX_ATTEMPTS);
                try {
                    sleeper.sleep(wait * 1000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrompido durante a espera da Groq", ie);
                }
            }
        }
    }

    /** Segundos de áudio cobrados: o campo duration da resposta ou, sem ele, o fim do último trecho. */
    private static int seconds(GroqResponse r) {
        if (r == null) return 0;
        if (r.duration() != null) return (int) Math.ceil(r.duration());
        if (r.segments() == null || r.segments().isEmpty()) return 0;
        return (int) Math.ceil(r.segments().get(r.segments().size() - 1).end());
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** O {@code error.message} da resposta 429 da Groq, curto e numa linha (não traz nada da reunião). */
    static String limitMessage(String body) {
        if (body == null || body.isBlank()) return "sem mensagem";
        try {
            String m = MAPPER.readTree(body).path("error").path("message").asText("").replaceAll("\\s+", " ").strip();
            if (m.isEmpty()) return "sem mensagem";
            return m.length() <= 300 ? m : m.substring(0, 300) + "…";
        } catch (Exception ex) {
            return "sem mensagem";
        }
    }

    private static long retryAfterSec(HttpClientErrorException e) {
        String header = e.getResponseHeaders() == null ? null : e.getResponseHeaders().getFirst("retry-after");
        try {
            return header == null ? 0 : Math.max(0, (long) Math.ceil(Double.parseDouble(header.trim())));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static void deleteTree(Path dir) {
        if (dir == null) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // melhor esforço
        }
    }
}
