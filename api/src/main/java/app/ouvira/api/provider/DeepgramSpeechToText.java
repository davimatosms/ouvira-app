package app.ouvira.api.provider;

import app.ouvira.api.exception.RateLimitedException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Transcrição e separação de falantes na Deepgram (Nova-3), numa chamada só. Fica desligada por padrão: só existe com
 * {@code ouvira.deepgram.enabled=true} e {@code ouvira.deepgram.api-key} preenchida (env DEEPGRAM_ENABLED e
 * DEEPGRAM_API_KEY). Ligada, passa na frente da Groq e do sherpa ({@link Primary}); se a Deepgram falhar, a transcrição
 * cai na Groq e a separação de falantes no sherpa, quando eles estiverem configurados.
 *
 * <p>Todo pedido vai com {@code mip_opt_out=true}: a Deepgram não usa o áudio para treinar modelos.
 *
 * <p>O pipeline transcreve o áudio original e depois pede os falantes do WAV. Para não pagar o mesmo áudio duas vezes,
 * os falantes que vieram na transcrição ficam guardados na thread do job e são devolvidos no {@link #diarize}, desde que
 * a duração bata. Sem eles (reunião ao vivo, que já veio transcrita em pedaços), o WAV vai para a Deepgram.
 */
@Component
@Primary
@ConditionalOnExpression("${ouvira.deepgram.enabled:false} && '${ouvira.deepgram.api-key:}' != ''")
public class DeepgramSpeechToText implements SpeechToText, Diarizer {

    private static final Logger log = LoggerFactory.getLogger(DeepgramSpeechToText.class);

    /** Os falantes guardados valem por este tempo e só para um áudio com a mesma duração (folga de 2 s). */
    static final long REMEMBER_MS = 60 * 60 * 1000L;
    static final long DURATION_SLACK_MS = 2000;

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Word(double start, double end, Integer speaker, String word,
                @JsonProperty("punctuated_word") String punctuatedWord) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Alternative(String transcript, List<Word> words) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Channel(List<Alternative> alternatives) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Utterance(double start, double end, Integer speaker, String transcript) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Results(List<Channel> channels, List<Utterance> utterances) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Metadata(Double duration) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(Metadata metadata, Results results) {}

    record Remembered(List<SpeakerSegment> speakers, long durationMs, long at) {}

    private final ThreadLocal<Remembered> lastSpeakers = new ThreadLocal<>();
    LongSupplier now = System::currentTimeMillis;

    private final RestClient http;
    private final AudioConverter converter;
    private final String model;
    private final String language;
    private final ObjectProvider<SpeechToText> speechFallbacks;
    private final ObjectProvider<Diarizer> diarizerFallbacks;

    @Autowired
    public DeepgramSpeechToText(AudioConverter converter,
                                @Value("${ouvira.deepgram.api-key}") String apiKey,
                                @Value("${ouvira.deepgram.model:nova-3}") String model,
                                @Value("${ouvira.deepgram.language:pt-BR}") String language,
                                @Value("${ouvira.deepgram.base-url:https://api.deepgram.com/v1}") String baseUrl,
                                ObjectProvider<SpeechToText> speechFallbacks,
                                ObjectProvider<Diarizer> diarizerFallbacks) {
        this(withTimeout(RestClient.builder()), converter, apiKey, model, language, baseUrl, speechFallbacks,
                diarizerFallbacks);
    }

    DeepgramSpeechToText(RestClient.Builder builder, AudioConverter converter, String apiKey, String model,
                         String language, String baseUrl, ObjectProvider<SpeechToText> speechFallbacks,
                         ObjectProvider<Diarizer> diarizerFallbacks) {
        this.http = builder.baseUrl(baseUrl).defaultHeader("Authorization", "Token " + apiKey).build();
        this.converter = converter;
        this.model = model;
        this.language = language;
        this.speechFallbacks = speechFallbacks;
        this.diarizerFallbacks = diarizerFallbacks;
    }

    /** Reunião de 2 horas leva alguns minutos na Deepgram; o limite só evita um pedido preso para sempre. */
    static RestClient.Builder withTimeout(RestClient.Builder builder) {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofMinutes(20));
        return builder.requestFactory(factory);
    }

    @Override
    public Transcript transcribe(Path audio, String language) {
        Response response;
        try {
            response = call(audio);
        } catch (RestClientException | IllegalStateException e) {
            Optional<SpeechToText> fallback = speechFallbacks.orderedStream().filter(s -> s != this).findFirst();
            if (fallback.isEmpty()) throw asJobError(e);
            log.warn("Deepgram falhou na transcrição ({}); usando a reserva {}", e.getMessage(),
                    fallback.get().getClass().getSimpleName());
            return fallback.get().transcribe(audio, language);
        }
        List<Transcript.Segment> segments = segments(response);
        lastSpeakers.set(new Remembered(speakers(response), durationMs(response), now.getAsLong()));
        String text = String.join(" ", segments.stream().map(Transcript.Segment::text).toList());
        return new Transcript(language, text, segments);
    }

    @Override
    public List<SpeakerSegment> diarize(Path audio) {
        Remembered remembered = lastSpeakers.get();
        lastSpeakers.remove();
        if (remembered != null && now.getAsLong() - remembered.at() <= REMEMBER_MS && sameLength(audio, remembered)) {
            return remembered.speakers();
        }
        try {
            return speakers(call(audio));
        } catch (RestClientException | IllegalStateException e) {
            Optional<Diarizer> fallback = diarizerFallbacks.orderedStream().filter(d -> d != this).findFirst();
            if (fallback.isPresent()) {
                log.warn("Deepgram falhou na separação de falantes ({}); usando a reserva {}", e.getMessage(),
                        fallback.get().getClass().getSimpleName());
                return fallback.get().diarize(audio);
            }
            // sem falantes, o alinhamento põe tudo em "Falante 1" em vez de perder a reunião
            log.warn("Deepgram falhou na separação de falantes ({}); reunião fica sem separação", e.getMessage());
            return List.of();
        }
    }

    private boolean sameLength(Path audio, Remembered remembered) {
        if (remembered.durationMs() <= 0) return false;
        try {
            long ms = converter.durationSec(audio) * 1000L;
            return Math.abs(ms - remembered.durationMs()) <= DURATION_SLACK_MS;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private Response call(Path audio) {
        Response response = http.post()
                .uri(b -> b.path("/listen")
                        .queryParam("model", model)
                        .queryParam("language", language)
                        .queryParam("diarize", true)
                        .queryParam("punctuate", true)
                        .queryParam("smart_format", true)
                        .queryParam("utterances", true)
                        .queryParam("mip_opt_out", true)
                        .build())
                .contentType(mediaType(audio))
                .body(new FileSystemResource(audio))
                .retrieve()
                .body(Response.class);
        if (response == null || response.results() == null) {
            throw new IllegalStateException("A Deepgram respondeu sem resultado");
        }
        return response;
    }

    private static RuntimeException asJobError(RuntimeException e) {
        if (e instanceof HttpClientErrorException.TooManyRequests tooMany) {
            String retry = tooMany.getResponseHeaders() == null ? null : tooMany.getResponseHeaders().getFirst("Retry-After");
            long sec = 60;
            try {
                if (retry != null) sec = Math.max(1, Long.parseLong(retry.trim()));
            } catch (NumberFormatException ignored) {
                // fica o padrão
            }
            return new RateLimitedException("A Deepgram pediu para esperar", sec);
        }
        return new IllegalStateException("Falha na transcrição pela Deepgram: " + e.getMessage(), e);
    }

    static MediaType mediaType(Path audio) {
        String name = audio.getFileName().toString().toLowerCase(Locale.ROOT);
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1) : "";
        return switch (ext) {
            case "webm" -> MediaType.parseMediaType("audio/webm");
            case "ogg", "opus", "oga" -> MediaType.parseMediaType("audio/ogg");
            case "wav" -> MediaType.parseMediaType("audio/wav");
            case "mp3" -> MediaType.parseMediaType("audio/mpeg");
            case "m4a", "mp4", "aac" -> MediaType.parseMediaType("audio/mp4");
            case "flac" -> MediaType.parseMediaType("audio/flac");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }

    /** Uma frase por fala (utterance). Sem elas, um trecho só com o texto inteiro. */
    static List<Transcript.Segment> segments(Response response) {
        List<Transcript.Segment> out = new ArrayList<>();
        List<Utterance> utterances = response.results().utterances();
        if (utterances != null) {
            for (Utterance u : utterances) {
                String text = u.transcript() == null ? "" : u.transcript().trim();
                if (!text.isEmpty()) out.add(new Transcript.Segment(ms(u.start()), ms(u.end()), text));
            }
        }
        if (out.isEmpty()) {
            Alternative alt = firstAlternative(response);
            if (alt != null && alt.transcript() != null && !alt.transcript().isBlank()) {
                List<Word> words = alt.words() == null ? List.of() : alt.words();
                long start = words.isEmpty() ? 0 : ms(words.get(0).start());
                long end = words.isEmpty() ? durationMs(response) : ms(words.get(words.size() - 1).end());
                out.add(new Transcript.Segment(start, Math.max(start, end), alt.transcript().trim()));
            }
        }
        return out;
    }

    /** Falantes pelas falas, juntando as seguidas do mesmo falante. Sem falas, pelas palavras. */
    static List<SpeakerSegment> speakers(Response response) {
        List<SpeakerSegment> raw = new ArrayList<>();
        List<Utterance> utterances = response.results().utterances();
        if (utterances != null && !utterances.isEmpty()) {
            for (Utterance u : utterances) {
                if (u.speaker() != null) raw.add(new SpeakerSegment(ms(u.start()), ms(u.end()), label(u.speaker())));
            }
        } else {
            Alternative alt = firstAlternative(response);
            if (alt != null && alt.words() != null) {
                for (Word w : alt.words()) {
                    if (w.speaker() != null) raw.add(new SpeakerSegment(ms(w.start()), ms(w.end()), label(w.speaker())));
                }
            }
        }
        List<SpeakerSegment> merged = new ArrayList<>();
        for (SpeakerSegment s : raw) {
            SpeakerSegment last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last != null && last.speakerId().equals(s.speakerId())) {
                merged.set(merged.size() - 1, new SpeakerSegment(last.startMs(), Math.max(last.endMs(), s.endMs()), s.speakerId()));
            } else {
                merged.add(s);
            }
        }
        return merged;
    }

    private static Alternative firstAlternative(Response response) {
        List<Channel> channels = response.results().channels();
        if (channels == null || channels.isEmpty()) return null;
        List<Alternative> alts = channels.get(0).alternatives();
        return alts == null || alts.isEmpty() ? null : alts.get(0);
    }

    private static long durationMs(Response response) {
        return response.metadata() == null || response.metadata().duration() == null ? 0 : ms(response.metadata().duration());
    }

    private static String label(int speaker) {
        return "SPEAKER_%02d".formatted(speaker);
    }

    private static long ms(double seconds) {
        return Math.round(seconds * 1000);
    }
}
