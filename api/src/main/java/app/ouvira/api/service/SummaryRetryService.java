package app.ouvira.api.service;

import app.ouvira.api.dto.MeetingSummary;
import app.ouvira.api.dto.SummaryRetryResponse;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.LlmException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.TooManyRequestsException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Refazer resumo: quando a reunião ficou pronta mas a IA falhou ao resumir, refaz só o resumo a partir da
 * transcrição salva. Não transcreve de novo, então não gasta cota de áudio, só tokens do resumo.
 * Roda em segundo plano (com os limites da Groq pode levar alguns minutos) e um de cada vez.
 */
@Service
public class SummaryRetryService {

    private static final Logger log = LoggerFactory.getLogger(SummaryRetryService.class);
    /** ~4 caracteres por token, mais a resposta: só para conferir se cabe na cota do dia. */
    private static final int CHARS_PER_TOKEN = 4;
    private static final int OUTPUT_TOKENS = 3000;

    private final MeetingRepository meetings;
    private final SegmentRepository segments;
    private final SpeakerRepository speakers;
    private final SummaryRepository summaries;
    private final SummaryService summaryService;
    private final MeetingPipeline pipeline;
    private final GroqQuotaService quota;
    private final TransactionTemplate tx;
    private final ExecutorService executor;

    private final Set<Long> running = ConcurrentHashMap.newKeySet();
    /** Última tentativa que falhou de novo, para a tela avisar em vez de esperar para sempre. */
    private final Set<Long> failed = ConcurrentHashMap.newKeySet();

    @Autowired
    public SummaryRetryService(MeetingRepository meetings, SegmentRepository segments, SpeakerRepository speakers,
                               SummaryRepository summaries, SummaryService summaryService, MeetingPipeline pipeline,
                               GroqQuotaService quota, PlatformTransactionManager txManager) {
        this(meetings, segments, speakers, summaries, summaryService, pipeline, quota, txManager,
                Executors.newSingleThreadExecutor(r -> new Thread(r, "refazer-resumo")));
    }

    SummaryRetryService(MeetingRepository meetings, SegmentRepository segments, SpeakerRepository speakers,
                        SummaryRepository summaries, SummaryService summaryService, MeetingPipeline pipeline,
                        GroqQuotaService quota, PlatformTransactionManager txManager, ExecutorService executor) {
        this.meetings = meetings;
        this.segments = segments;
        this.speakers = speakers;
        this.summaries = summaries;
        this.summaryService = summaryService;
        this.pipeline = pipeline;
        this.quota = quota;
        this.tx = new TransactionTemplate(txManager);
        this.executor = executor;
    }

    @PreDestroy
    void stop() {
        executor.shutdownNow();
    }

    /** Começa a refazer o resumo. Só o dono, só reunião pronta cujo resumo é o aviso de falha. */
    public SummaryRetryResponse start(long userId, long meetingId) {
        Meeting meeting = meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        if (running.contains(meetingId)) return new SummaryRetryResponse(true, false);
        if (!Meeting.DONE.equals(meeting.getStatus()) || !summaryFailed(meetingId)) {
            throw new ConflictException("Esta reunião já tem resumo.");
        }
        List<Aligner.Turn> turns = turns(meetingId);
        if (turns.isEmpty()) throw new ConflictException("Esta reunião não tem transcrição para resumir.");

        long chars = turns.stream().mapToLong(t -> t.text().length()).sum();
        if (quota.llmDeferUntil(chars / CHARS_PER_TOKEN + OUTPUT_TOKENS, 1.0).isPresent()) {
            throw new TooManyRequestsException("A cota gratuita de IA de hoje acabou. Tente de novo amanhã.");
        }
        if (!running.add(meetingId)) return new SummaryRetryResponse(true, false);
        failed.remove(meetingId);
        executor.execute(() -> run(meetingId, meeting.getType(), MeetingPipeline.meetingDate(meeting), turns));
        return new SummaryRetryResponse(true, false);
    }

    /** Situação para a tela: ainda refazendo, ou a última tentativa falhou. */
    public SummaryRetryResponse status(long userId, long meetingId) {
        meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        return new SummaryRetryResponse(running.contains(meetingId), failed.contains(meetingId));
    }

    void run(long meetingId, String type, java.time.LocalDate date, List<Aligner.Turn> turns) {
        try {
            MeetingSummary result = summaryService.summarize(turns, type, date);
            tx.executeWithoutResult(s -> pipeline.writeSummary(meetingId, result));
            pipeline.index(meetingId);
            log.info("Reunião {}: resumo refeito a partir da transcrição salva", meetingId);
        } catch (LlmException e) {
            failed.add(meetingId);
            log.error("Reunião {}: refazer resumo falhou de novo: {}", meetingId, e.getMessage());
        } catch (RuntimeException e) {
            failed.add(meetingId);
            log.error("Reunião {}: erro ao refazer o resumo", meetingId, e);
        } finally {
            running.remove(meetingId);
        }
    }

    private boolean summaryFailed(long meetingId) {
        return summaries.findById(meetingId).map(s -> MeetingPipeline.isSummaryFailed(s.getSummaryMd())).orElse(true);
    }

    /** Monta as falas a partir dos trechos salvos; o rótulo do falante leva o nome do Meet, como no pipeline. */
    List<Aligner.Turn> turns(long meetingId) {
        Map<Long, String> labels = speakers.findByMeetingIdOrderByIdAsc(meetingId).stream()
                .collect(Collectors.toMap(Speaker::getId, Speaker::getLabel, (a, b) -> a));
        List<Aligner.Turn> turns = new ArrayList<>();
        for (Segment seg : segments.findByMeetingIdOrderByStartMsAsc(meetingId)) {
            if (seg.getText() == null || seg.getText().isBlank()) continue;
            String label = labels.getOrDefault(seg.getSpeakerId(), "S?");
            turns.add(new Aligner.Turn(label, seg.getStartMs(), seg.getEndMs(), seg.getText()));
        }
        return turns;
    }
}
