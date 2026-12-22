package app.ouvira.api.service;

import app.ouvira.api.model.GroqUsage;
import app.ouvira.api.model.Job;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.GroqUsageRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;

/**
 * Livro de uso da cota gratuita da Groq. A cota é da conta, dividida entre todos os usuários.
 * Os providers registram o que gastaram; o worker e a previsão da fila consultam o que sobra.
 * As janelas são de hora e de dia em UTC.
 *
 * Limites padrão do plano gratuito (conferidos em 29/11/2026 em https://console.groq.com/docs/rate-limits):
 * whisper-large-v3: 10 RPM, 100 RPD (conferido em 22/12/2026), 1,8K audio s/hora.
 * openai/gpt-oss-120b: 30 RPM, 1K RPD, 8K TPM, 200K TPD. O llama-3.3-70b-versatile não está na tabela gratuita.
 */
@Service
public class GroqQuotaService {

    private static final Logger log = LoggerFactory.getLogger(GroqQuotaService.class);

    public static final String STT = "STT";
    public static final String STT_TURBO = "STT_TURBO";
    public static final String LLM = "LLM";
    static final String HOUR = "HOUR";
    static final String DAY = "DAY";

    /** Custo estimado de um job: segundos de áudio e tokens do resumo (entrada e saída). */
    public record Cost(int audioSeconds, long tokens) {}

    /** O que ainda cabe nas janelas atuais, em segundos de áudio (a cota de tokens é convertida em áudio). */
    public record Remaining(long hourLeft, long dayLeft, long perHour, long perDay,
                            OffsetDateTime nextHour, OffsetDateTime nextDay) {}

    private final GroqUsageRepository repo;
    private final GroqQuotaAlert alert;
    private final AudioStorage storage;
    private final AudioConverter converter;
    private final Clock clock;
    private final long audioPerHour;
    private final long audioPerDay;
    private final long tokensPerDay;
    private final double tokensPerAudioSecond;
    private final long overheadTokens;
    private long liveReservePerMeeting = 900;

    static final long MIN_BACKOFF_SEC = 30;
    static final long MAX_BACKOFF_SEC = 15 * 60;

    /**
     * {@code progressed}: a última tentativa deixou menos áudio para enviar. {@code streak}: recusas seguidas sem
     * progresso antes desta.
     */
    private record Refusal(long pendingSeconds, boolean progressed, int streak) {}

    /** Jobs recusados pela Groq no meio da transcrição. */
    private final Map<Long, Refusal> refusals = new ConcurrentHashMap<>();

    public GroqQuotaService(GroqUsageRepository repo, GroqQuotaAlert alert, AudioStorage storage,
                            AudioConverter converter, Clock clock,
                            @Value("${ouvira.groq.limits.stt-audio-seconds-per-hour:7200}") long audioPerHour,
                            @Value("${ouvira.groq.limits.stt-audio-seconds-per-day:28800}") long audioPerDay,
                            @Value("${ouvira.groq.limits.llm-tokens-per-day:200000}") long tokensPerDay,
                            @Value("${ouvira.groq.estimate.tokens-per-audio-second:5}") double tokensPerAudioSecond,
                            @Value("${ouvira.groq.estimate.overhead-tokens:3000}") long overheadTokens) {
        this.repo = repo;
        this.alert = alert;
        this.storage = storage;
        this.converter = converter;
        this.clock = clock;
        this.audioPerHour = audioPerHour;
        this.audioPerDay = audioPerDay;
        this.tokensPerDay = tokensPerDay;
        this.tokensPerAudioSecond = tokensPerAudioSecond;
        this.overheadTokens = overheadTokens;
    }

    /** Segundos de áudio por hora guardados para cada reunião ao vivo (no máximo metade da hora para todas). */
    @Value("${ouvira.groq.live-reserve-seconds-per-meeting:900}")
    void setLiveReservePerMeeting(long seconds) {
        this.liveReservePerMeeting = seconds;
    }

    private long requestsPerDay = 100;
    private long liveReserveRequests = 40;

    /** Pedidos de transcrição que o ao vivo nunca usa: ficam para as reuniões gravadas. */
    @Value("${ouvira.groq.limits.stt-requests-per-day:100}")
    void setRequestsPerDay(long requests) {
        this.requestsPerDay = requests;
    }

    @Value("${ouvira.groq.live-reserve-requests-per-day:40}")
    void setLiveReserveRequests(long requests) {
        this.liveReserveRequests = requests;
    }

    /** Há um modelo reserva de transcrição, com cota própria? */
    private boolean turbo;

    @Value("${ouvira.groq.stt-fallback-model:whisper-large-v3-turbo}")
    void setFallbackModel(String model) {
        this.turbo = !model.isBlank();
    }

    private List<String> sttKinds() {
        return turbo ? List.of(STT_TURBO, STT) : List.of(STT);
    }

    /** Modelo que a Groq recusou: até quando, e se o prazo veio dela ({@code known}) ou é o nosso mínimo. */
    private record Block(Instant until, boolean known) {}

    /** A cota é da conta: a recusa vale para todos os jobs e para o ao vivo. */
    private final Map<String, Block> blocks = new ConcurrentHashMap<>();

    public void sttModelRefused(boolean turboModel, long retryAfterSec) {
        blocks.put(turboModel ? STT_TURBO : STT, new Block(
                clock.instant().plusSeconds(retryAfterSec > 0 ? retryAfterSec : MIN_BACKOFF_SEC), retryAfterSec > 0));
    }

    /** Segundos até o modelo liberar; 0 = pode chamar. */
    public long sttBlockedSec(boolean turboModel) {
        return blockedSec(turboModel ? STT_TURBO : STT);
    }

    private long blockedSec(String kind) {
        Block b = blocks.get(kind);
        if (b == null) return 0;
        long millis = Duration.between(clock.instant(), b.until()).toMillis();
        return millis <= 0 ? 0 : (millis + 999) / 1000;
    }

    /** Segundos até o primeiro modelo liberar; 0 se algum já está livre. A previsão usa o mesmo prazo. */
    public long sttAllBlockedSec() {
        return sttKinds().stream().mapToLong(this::blockedSec).min().orElse(0);
    }

    /** Para reagendar: o menor prazo entre os recusados; 0 quando a Groq não informou prazo nenhum. */
    public long sttRetrySec() {
        List<String> active = sttKinds().stream().filter(k -> blockedSec(k) > 0).toList();
        if (active.stream().noneMatch(k -> blocks.get(k).known())) return 0;
        return active.stream().mapToLong(this::blockedSec).min().orElse(0);
    }

    // ---- registro (chamado pelos providers) ----

    /** Uso do modelo reserva, contado à parte. */
    public void recordTurboAudio(int audioSeconds, HttpHeaders headers) {
        record(STT_TURBO, audioSeconds, 0, headers);
    }

    public void recordAudio(int audioSeconds, HttpHeaders headers) {
        record(STT, audioSeconds, 0, headers);
    }

    public void recordTokens(long tokens, HttpHeaders headers) {
        record(LLM, 0, tokens, headers);
    }

    private void record(String kind, int audioSeconds, long tokens, HttpHeaders headers) {
        try {
            Long remReq = header(headers, "x-ratelimit-remaining-requests");
            Long remTok = header(headers, "x-ratelimit-remaining-tokens");
            repo.add(kind, HOUR, hourStart(), audioSeconds, 1, tokens, remReq, remTok);
            repo.add(kind, DAY, dayStart(), audioSeconds, 1, tokens, remReq, remTok);
            if (alert != null) alert.check(kind, repo.find(kind, DAY, dayStart()));
        } catch (RuntimeException e) {
            // o livro nunca derruba a transcrição ou o resumo
            log.warn("Não foi possível registrar o uso da Groq: {}", e.getMessage());
        }
    }

    private static Long header(HttpHeaders headers, String name) {
        String v = headers == null ? null : headers.getFirst(name);
        if (v == null) return null;
        try {
            return (long) Double.parseDouble(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---- estimativa e decisão ----

    public Cost estimate(int audioSeconds) {
        return new Cost(audioSeconds, Math.round(audioSeconds * tokensPerAudioSecond) + overheadTokens);
    }

    /** Preenche a duração do job (uma vez) medindo o áudio guardado. Devolve null se não der para medir. */
    public Integer ensureDuration(Job job) {
        if (job.getAudioSeconds() == null) {
            try {
                int sec = converter.durationSec(storage.resolve(job.getAudioPath()));
                if (sec > 0) job.setAudioSeconds(sec);
            } catch (RuntimeException e) {
                log.warn("Não foi possível medir o áudio do job {}: {}", job.getId(), e.getMessage());
            }
        }
        return job.getAudioSeconds();
    }

    /**
     * Se o job não couber nas janelas atuais, devolve quando tentar de novo (início da próxima janela).
     * Um job maior que a janela inteira só espera a janela esvaziar, para nunca ficar preso.
     */
    public Optional<OffsetDateTime> deferUntil(Job job) {
        Integer duration = ensureDuration(job);
        if (duration == null) return Optional.empty();
        Cost cost = estimate(duration);
        OffsetDateTime hour = hourStart();
        OffsetDateTime day = dayStart();
        GroqUsage llmDay = repo.find(LLM, DAY, day);

        OffsetDateTime until = null;
        long toSend = audioToSend(job, duration);
        // basta um modelo ter cota; a reserva da hora para o ao vivo fica no modelo que ele usa primeiro
        boolean hourOk = sttKinds().stream().anyMatch(k -> fits(repo.find(k, HOUR, hour).audioSeconds(), toSend,
                audioPerHour - (k.equals(sttKinds().get(0)) ? liveReserve() : 0)));
        if (!groqDeadlineStands(job) && !hourOk) {
            until = hour.plusHours(1);
        }
        boolean sttDayOk = sttKinds().stream().map(k -> repo.find(k, DAY, day))
                .anyMatch(u -> !exhausted(u) && fits(u.audioSeconds(), toSend, audioPerDay));
        boolean dayFull = !sttDayOk || !fits(llmDay.tokens(), cost.tokens(), tokensPerDay) || exhausted(llmDay);
        if (dayFull) {
            until = day.plusDays(1);
        }
        return Optional.ofNullable(until);
    }

    /**
     * A Groq recusou o job no meio da transcrição; {@code pendingSeconds} é o que falta enviar. Devolve em quantos
     * segundos tentar: o prazo dela ou, sem prazo utilizável ({@code retryAfterSec} 0), 30 s dobrando a cada recusa
     * sem progresso, até 15 min. Fica só na memória, como os pedaços já transcritos: se a API reiniciar, os dois se
     * perdem juntos.
     */
    public long sttRefused(long jobId, long pendingSeconds, long retryAfterSec) {
        Refusal r = refusals.compute(jobId, (id, last) -> {
            boolean progressed = last == null || pendingSeconds < last.pendingSeconds();
            return new Refusal(pendingSeconds, progressed, progressed ? 0 : last.streak() + 1);
        });
        if (retryAfterSec > 0) return retryAfterSec;
        return Math.min(MAX_BACKOFF_SEC, MIN_BACKOFF_SEC << Math.min(r.streak(), 10));
    }

    /** O job terminou (ou desistiu): esquece a recusa. */
    public void forget(long jobId) {
        refusals.remove(jobId);
    }

    /** A recusa do job, só se houve progresso: sem ele vale a regra normal (áudio inteiro contra a hora). */
    private Refusal progressing(Job job) {
        Refusal r = job.getId() == null ? null : refusals.get(job.getId());
        return r != null && r.progressed() ? r : null;
    }

    /** Áudio que o job ainda vai mandar para a Groq: tudo ou, depois de uma recusa com progresso, só o que falta. */
    long audioToSend(Job job, int duration) {
        Refusal r = progressing(job);
        return r == null ? duration : r.pendingSeconds();
    }

    /**
     * Depois de uma recusa com progresso, o prazo da Groq (já no {@code run_after}) vale mais que a nossa estimativa
     * por hora cheia: a janela dela é móvel. A reserva da transcrição ao vivo continua valendo.
     */
    boolean groqDeadlineStands(Job job) {
        return progressing(job) != null && liveReserve() == 0;
    }

    /**
     * Para usos interativos do LLM (Perguntar): se {@code tokens} extras passariam de {@code maxDayFraction}
     * da cota diária de tokens (ou a Groq já zerou os pedidos), devolve quando tentar de novo (próximo dia UTC).
     * O resto da cota fica reservado para o resumo das reuniões.
     */
    public Optional<OffsetDateTime> llmDeferUntil(long tokens, double maxDayFraction) {
        OffsetDateTime day = dayStart();
        GroqUsage llmDay = repo.find(LLM, DAY, day);
        boolean full = exhausted(llmDay) || llmDay.tokens() + tokens > tokensPerDay * maxDayFraction;
        return full ? Optional.of(day.plusDays(1)) : Optional.empty();
    }

    /**
     * Transcrição ao vivo: cabe agora? Ela usa a parte da hora que {@link #deferUntil} deixa reservada, então
     * confere contra o limite inteiro. Para antes de chegar aos pedidos do dia reservados às gravadas. Sem cota, a transcrição fica para o fim da reunião.
     */
    public boolean liveAllowed(int audioSeconds) {
        return sttKinds().stream().anyMatch(k -> liveAllowed(k, audioSeconds));
    }

    /** O mesmo, para um modelo só: a reserva de pedidos vale em cada um. */
    public boolean liveAllowed(boolean turboModel, int audioSeconds) {
        return liveAllowed(turboModel ? STT_TURBO : STT, audioSeconds);
    }

    private boolean liveAllowed(String kind, int audioSeconds) {
        GroqUsage sttHour = repo.find(kind, HOUR, hourStart());
        GroqUsage sttDay = repo.find(kind, DAY, dayStart());
        return !exhausted(sttHour) && !exhausted(sttDay)
                && sttDay.requests() < requestsPerDay - liveReserveRequests
                && sttHour.audioSeconds() + audioSeconds <= audioPerHour
                && sttDay.audioSeconds() + audioSeconds <= audioPerDay;
    }

    private long liveReserve() {
        long live;
        try {
            live = repo.countLiveMeetings();
        } catch (RuntimeException e) {
            live = 0;
        }
        return Math.min(live * liveReservePerMeeting, audioPerHour / 2);
    }

    private static boolean fits(long used, long need, long limit) {
        return used + Math.min(need, limit) <= limit;
    }

    private static boolean exhausted(GroqUsage u) {
        return u.remainingRequests() != null && u.remainingRequests() <= 0;
    }

    /** O que sobra agora, para a previsão. O limite diário vale o menor entre áudio e tokens. */
    public Remaining remaining() {
        OffsetDateTime hour = hourStart();
        OffsetDateTime day = dayStart();
        // com o modelo reserva, a cota de áudio dos dois soma; os tokens do resumo continuam um teto só
        int models = sttKinds().size();
        long dayCapacity = Math.min(audioPerDay * models, Math.max(0, Math.round((tokensPerDay - overheadTokens) / tokensPerAudioSecond)));
        GroqUsage llmDay = repo.find(LLM, DAY, day);
        long sttDayLeft = 0;
        long sttHourLeft = 0;
        for (String kind : sttKinds()) {
            GroqUsage used = repo.find(kind, DAY, day);
            if (exhausted(used)) continue;
            sttDayLeft += Math.max(0, audioPerDay - used.audioSeconds());
            sttHourLeft += Math.max(0, audioPerHour - repo.find(kind, HOUR, hour).audioSeconds());
        }
        long tokenDayLeftAsAudio = Math.max(0, Math.round((tokensPerDay - llmDay.tokens()) / tokensPerAudioSecond));
        long dayLeft = exhausted(llmDay) ? 0 : Math.min(sttDayLeft, tokenDayLeftAsAudio);
        long hourLeft = Math.min(sttHourLeft, dayLeft);
        return new Remaining(hourLeft, dayLeft, Math.min(audioPerHour * models, dayCapacity), dayCapacity,
                hour.plusHours(1), day.plusDays(1));
    }

    private OffsetDateTime hourStart() {
        return OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.HOURS);
    }

    private OffsetDateTime dayStart() {
        return OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.DAYS);
    }
}
