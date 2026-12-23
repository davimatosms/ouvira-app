package app.ouvira.api.service;

import app.ouvira.api.dto.MeetingSummary;
import app.ouvira.api.exception.LlmException;
import app.ouvira.api.exception.PermanentJobException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.MeetingErrorCode;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.Summary;
import app.ouvira.api.model.Task;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.provider.Diarizer;
import app.ouvira.api.provider.SpeakerSegment;
import app.ouvira.api.provider.SpeechToText;
import app.ouvira.api.provider.SttScope;
import app.ouvira.api.provider.Transcript;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pipeline de uma reunião. Cada etapa é um método; o progresso vai pro banco antes de cada uma.
 * Os fornecedores vêm das interfaces (reais ou falsos, conforme a configuração).
 */
@Service
public class MeetingPipeline {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(MeetingPipeline.class);

    public static final int MAX_DURATION_SEC = 2 * 60 * 60;

    private final SpeechToText speechToText;
    private final Diarizer diarizer;
    private final SummaryService summaryService;
    private final AudioStorage storage;
    private final AudioConverter converter;
    private final MeetingRepository meetings;
    private final SpeakerRepository speakers;
    private final SegmentRepository segments;
    private final SummaryRepository summaries;
    private final TaskRepository tasks;
    private final JobQueueRepository jobs;
    private final UsageService usage;
    private final MeetingNotifier notifier;
    private final WebhookService webhooks;
    private final ChunkIndexer indexer;
    private final TransactionTemplate tx;
    private final PlanService plans;
    private final LiveTranscriptionService live;
    private final ParticipantMailer participantMailer;
    private final MeetSpeakers meetSpeakers;

    /** O áudio que fica guardado: chave no storage, tamanho e tipo. */
    record KeptAudio(String key, long sizeBytes, String contentType) {}

    public MeetingPipeline(SpeechToText speechToText, Diarizer diarizer, SummaryService summaryService, AudioStorage storage,
                           AudioConverter converter,
                           MeetingRepository meetings, SpeakerRepository speakers, SegmentRepository segments,
                           SummaryRepository summaries, TaskRepository tasks, JobQueueRepository jobs,
                           UsageService usage, MeetingNotifier notifier, WebhookService webhooks, ChunkIndexer indexer,
                           PlatformTransactionManager txManager,
                           PlanService plans, LiveTranscriptionService live, ParticipantMailer participantMailer,
                           MeetSpeakers meetSpeakers) {
        this.participantMailer = participantMailer;
        this.meetSpeakers = meetSpeakers;
        this.plans = plans;
        this.live = live;
        this.speechToText = speechToText;
        this.diarizer = diarizer;
        this.summaryService = summaryService;
        this.storage = storage;
        this.converter = converter;
        this.meetings = meetings;
        this.speakers = speakers;
        this.segments = segments;
        this.summaries = summaries;
        this.tasks = tasks;
        this.jobs = jobs;
        this.usage = usage;
        this.notifier = notifier;
        this.webhooks = webhooks;
        this.indexer = indexer;
        this.tx = new TransactionTemplate(txManager);
    }

    /** Roda todas as etapas. Lança exceção se algo falhar; quem chama decide entre nova tentativa e FAILED. */
    public void run(Job job) {
        Path tmp = null;
        try {
            tmp = Files.createTempDirectory("ouvira-job-");
            progress(job, "PREPARE", 5);
            Path audio = prepare(job);
            int durationSec = converter.durationSec(audio);
            if (durationSec > MAX_DURATION_SEC) {
                throw new PermanentJobException(MeetingErrorCode.AUDIO_TOO_LONG, "A reunião passa de 2 horas, que é o limite por arquivo.");
            }
            Path wav = converter.toWav16kMono(audio, tmp);

            progress(job, "TRANSCRIBE", 15);
            Transcript transcript = SttScope.of(job.getMeetingId(), () -> transcribe(job.getMeetingId(), audio, durationSec));
            if (words(transcript) < MIN_WORDS) {
                throw new PermanentJobException(MeetingErrorCode.NO_SPEECH,
                        "Não encontramos fala no áudio desta reunião (" + words(transcript) + " palavra(s) em "
                                + durationSec + " s).");
            }

            progress(job, "DIARIZE", 45);
            List<SpeakerSegment> speakerSegments = diarize(wav);

            progress(job, "ALIGN", 60);
            List<Aligner.Turn> turns = align(job.getMeetingId(), transcript, meetSpeakers(job.getMeetingId()), speakerSegments);

            progress(job, "SUMMARIZE", 70);
            MeetingSummary result = summarize(job.getMeetingId(), turns);

            progress(job, "SAVE", 90);
            save(job.getMeetingId(), durationSec, turns, result);
            index(job.getMeetingId());

            progress(job, "FINALIZE", 98);
            finish(job, durationSec, keepAudio(job, audio, tmp));
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível criar a pasta temporária: " + e.getMessage(), e);
        } finally {
            deleteTree(tmp);
        }
    }

    // ---- etapas ----

    Path prepare(Job job) {
        if (!storage.exists(job.getAudioPath())) {
            throw new PermanentJobException(MeetingErrorCode.AUDIO_NOT_FOUND, "O áudio desta reunião não foi encontrado.");
        }
        return storage.resolve(job.getAudioPath());
    }

    Transcript transcribe(Path audio) {
        return speechToText.transcribe(audio, "pt");
    }

    /**
     * Reunião ao vivo: aproveita os trechos já transcritos durante a gravação e só transcreve o que sobrou
     * depois deles (com 2 s de sobreposição). Sem transcrição ao vivo, transcreve o áudio inteiro.
     */
    Transcript transcribe(Long meetingId, Path audio, int durationSec) {
        LiveTranscriptionService.Live done = live == null ? null : live.liveTranscript(meetingId);
        if (done == null) return transcribe(audio);
        List<Transcript.Segment> all = new ArrayList<>(done.segments());
        long end = durationSec * 1000L;
        if (done.coveredMs() < end - 1000) {
            all.addAll(live.window(audio, Math.max(0, done.coveredMs() - LiveTranscriptionService.OVERLAP_MS), end, done.coveredMs()));
        }
        String text = all.stream().map(Transcript.Segment::text).collect(Collectors.joining(" "));
        return new Transcript("pt", text, all);
    }

    List<SpeakerSegment> diarize(Path audio) {
        return diarizer.diarize(audio);
    }

    List<Aligner.Turn> align(Transcript transcript, List<SpeakerSegment> speakerSegments) {
        return Aligner.align(transcript, speakerSegments);
    }

    List<Aligner.Turn> align(Long meetingId, Transcript transcript, List<SpeakerSegment> named, List<SpeakerSegment> speakerSegments) {
        NameOffset.Result offset = NameOffset.find(named, speakerSegments);
        if (offset != null) {
            // só números: nada de nome nem de texto no log
            log.info("Reunião {}: nomes x voz: deslocamento {} ms (correlação {} em 0, {} no melhor ponto, {} ms)", meetingId,
                    offset.shiftMs(), "%.2f".formatted(offset.atZero()), "%.2f".formatted(offset.best()), offset.bestMs());
            named = NameOffset.shift(named, offset.shiftMs());
        }
        return Aligner.align(transcript, named, speakerSegments);
    }

    /** Quem o Meet mostrou falando (robô). Melhor esforço: sem isso, a transcrição sai com "Falante N". */
    List<SpeakerSegment> meetSpeakers(Long meetingId) {
        if (meetSpeakers == null) return List.of();
        try {
            return meetSpeakers.timeline(meetingId);
        } catch (RuntimeException e) {
            log.warn("Reunião {}: sem os nomes do Meet: {}", meetingId, e.getMessage());
            return List.of();
        }
    }

    /**
     * Abaixo disto a transcrição é silêncio ou ruído: sem fala não há o que resumir, e a IA inventaria um resumo vazio
     * ("sem detalhes disponíveis"). A reunião falha com {@code NO_SPEECH}, sem e-mail de "pronta" nem para participantes.
     */
    static final int MIN_WORDS = 5;

    static int words(Transcript transcript) {
        if (transcript == null || transcript.segments() == null) return 0;
        int n = 0;
        for (Transcript.Segment s : transcript.segments()) {
            if (s == null || s.text() == null) continue;
            for (String w : s.text().strip().split("\\s+")) if (w.chars().anyMatch(Character::isLetterOrDigit)) n++;
        }
        return n;
    }

    /** Texto no lugar do resumo quando a IA falha: a transcrição continua salva e a reunião não volta para a fila. */
    static final String SUMMARY_FAILED_PREFIX = "O resumo desta reunião não ficou pronto";
    static final String SUMMARY_FAILED = SUMMARY_FAILED_PREFIX + ": a IA falhou ao resumir. "
            + "A transcrição está completa abaixo. Para tentar de novo, use Refazer resumo.";

    /** O resumo gravado é o aviso de falha (também o texto antigo, que mandava usar Reprocessar)? */
    static boolean isSummaryFailed(String summaryMd) {
        return summaryMd != null && summaryMd.startsWith(SUMMARY_FAILED_PREFIX);
    }

    /**
     * Resumo da reunião. Se a IA falhar (erro da Groq, limite ou JSON inválido), a reunião é salva com a
     * transcrição e um aviso no lugar do resumo, sem decisões nem tarefas. Repetir o job inteiro gastaria a
     * transcrição de novo e, com o mesmo erro, terminaria sem nada para a pessoa.
     */
    MeetingSummary summarize(Long meetingId, List<Aligner.Turn> turns) {
        Meeting meeting = meetings.findById(meetingId).orElse(null);
        String type = meeting == null ? "geral" : meeting.getType();
        try {
            return summaryService.summarize(turns, type, meetingDate(meeting));
        } catch (LlmException e) {
            log.error("Reunião {}: resumo falhou, salvando só a transcrição: {}", meetingId, e.getMessage());
            return new MeetingSummary(SUMMARY_FAILED, List.of(), List.of());
        }
    }

    static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    /** Dia da reunião em São Paulo (criação); sem data gravada, hoje. */
    static LocalDate meetingDate(Meeting meeting) {
        if (meeting != null && meeting.getCreatedAt() != null) {
            return meeting.getCreatedAt().atZoneSameInstant(ZONE).toLocalDate();
        }
        return LocalDate.now(ZONE);
    }

    /**
     * Rede de segurança para o prazo vindo do modelo. Prazo no passado: se passou mais de 60 dias e há menos de
     * 1 ano, o modelo provavelmente errou o ano (ex.: "10 de janeiro" dito em dezembro virou o janeiro anterior),
     * então sobe um ano. Passado recente (até 60 dias) ou muito antigo não é prazo de verdade: descarta.
     */
    static LocalDate fixDue(LocalDate due, LocalDate meetingDate) {
        if (due == null || meetingDate == null || !due.isBefore(meetingDate)) return due;
        if (due.isBefore(meetingDate.minusYears(1))) return null;
        if (!due.isBefore(meetingDate.minusDays(60))) return null;
        LocalDate next = due.plusYears(1);
        return next.isBefore(meetingDate) ? null : next;
    }

    /** Grava falantes, trechos, resumo e tarefas. Reprocessar substitui o resultado anterior. */
    void save(Long meetingId, int durationSec, List<Aligner.Turn> turns, MeetingSummary result) {
        tx.executeWithoutResult(status -> {
            tasks.deleteAllByMeeting(meetingId);
            segments.deleteAllByMeeting(meetingId);
            speakers.deleteAllByMeeting(meetingId);

            Map<String, Speaker> bySpeaker = new LinkedHashMap<>();
            for (Aligner.Turn turn : turns) {
                bySpeaker.computeIfAbsent(turn.speakerId(), label -> {
                    Speaker speaker = new Speaker(meetingId, label);
                    speaker.setDisplayName(MeetSpeakers.nameOf(label));   // nome do Meet; editável na tela
                    return speakers.save(speaker);
                });
            }
            List<Segment> rows = new ArrayList<>();
            for (Aligner.Turn turn : turns) {
                rows.add(new Segment(meetingId, bySpeaker.get(turn.speakerId()).getId(),
                        (int) turn.startMs(), (int) turn.endMs(), turn.text()));
            }
            segments.saveAll(rows);

            writeSummary(meetingId, result);
            meetings.findById(meetingId).ifPresent(m -> m.setDurationS(durationSec));
        });
    }

    /**
     * Grava o resumo e troca as tarefas da reunião. Chamar dentro de uma transação: o pipeline usa ao salvar,
     * e o Refazer resumo usa sozinho, sem mexer em falantes e trechos.
     */
    void writeSummary(Long meetingId, MeetingSummary result) {
        tasks.deleteAllByMeeting(meetingId);
        String model = summaryService.modelName();
        Summary summary = summaries.findById(meetingId).orElse(null);
        if (summary == null) {
            Summary created = new Summary(meetingId, result.summaryMd(), result.decisions(), model);
            created.replace(result.summaryMd(), result.decisions(), result.topics(), result.openQuestions(), model);
            created.setSentiment(result.sentiment());
            summaries.save(created);
        } else {
            summary.replace(result.summaryMd(), result.decisions(), result.topics(), result.openQuestions(), model);
            summary.setSentiment(result.sentiment());
        }

        LocalDate date = meetingDate(meetings.findById(meetingId).orElse(null));
        for (MeetingSummary.Task draft : result.tasks()) {
            Integer startMs = draft.startSec() == null ? null : draft.startSec() * 1000;
            tasks.save(new Task(meetingId, draft.owner(), draft.text().trim(), fixDue(parseDate(draft.due()), date), startMs));
        }
    }

    /** Indexa para o Perguntar. Melhor esforço: se falhar, a reunião fica pronta mesmo assim. */
    void index(Long meetingId) {
        try {
            indexer.index(meetingId);
        } catch (RuntimeException e) {
            log.warn("Não foi possível indexar a reunião {} para o Perguntar: {}", meetingId, e.getMessage());
        }
    }

    /**
     * Guarda a versão leve (Opus/Ogg) do áudio para a pessoa ouvir de novo. Se a conversão falhar, o arquivo
     * original enviado é que fica guardado: perder o áudio por causa do ffmpeg seria pior.
     */
    KeptAudio keepAudio(Job job, Path audio, Path tmp) {
        String original = job.getAudioPath();
        try {
            Path opus = converter.toOpus(audio, tmp);
            if (opus != null && !opus.equals(audio)) {
                long size = Files.size(opus);
                String key;
                try (InputStream in = Files.newInputStream(opus)) {
                    key = storage.save(in, "ogg");
                }
                return new KeptAudio(key, size, "audio/ogg");
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Não foi possível gerar o áudio leve da reunião {}; guardando o original: {}", job.getMeetingId(), e.getMessage());
        }
        long size = 0;
        try {
            size = Files.size(audio);
        } catch (IOException ignored) {
            // tamanho é só informativo
        }
        return new KeptAudio(original, size, AudioService.contentTypeOf(original));
    }

    /** Marca DONE, soma o uso do mês e guarda o áudio na reunião (com o prazo de retenção). */
    void finish(Job job, int durationSec, KeptAudio kept) {
        String originalKey = job.getAudioPath();
        long[] owner = new long[1];
        String[] title = new String[1];
        java.util.UUID[] publicId = new java.util.UUID[1];
        try {
            tx.executeWithoutResult(status -> {
            Meeting meeting = meetings.findById(job.getMeetingId()).orElseThrow();
            owner[0] = meeting.getOwnerId();
            title[0] = meeting.getTitle();
            publicId[0] = meeting.getPublicId();
            String previous = meeting.getAudioPath();
            meeting.attachAudio(kept.key(), kept.sizeBytes(), kept.contentType(),
                    java.time.OffsetDateTime.now().plusDays(plans.audioRetentionDays(meeting.getOwnerId())));
            if (previous != null && !previous.equals(kept.key())) storage.delete(previous);
            meeting.setStatus(Meeting.DONE);
            meeting.setStep("DONE");
            meeting.setProgress(100);
            meeting.setError(null);
            meeting.setErrorCode(null);
            usage.addSeconds(meeting.getOwnerId(), durationSec);

            Job fresh = jobs.findById(job.getId()).orElseThrow();
            fresh.setStatus(Job.DONE);
            fresh.setStep("DONE");
            fresh.setError(null);
            fresh.setLockedAt(null);
            fresh.setAudioPath(null);
            });
        } catch (RuntimeException e) {
            if (!kept.key().equals(originalKey)) storage.delete(kept.key());
            throw e;
        }
        // O original só sai quando a versão leve foi guardada; senão o próprio original é o áudio guardado.
        if (!kept.key().equals(originalKey)) storage.delete(originalKey);
        notifier.meetingReady(owner[0], job.getMeetingId(), publicId[0], title[0]);
        webhooks.meetingReady(owner[0], job.getMeetingId());
        if (participantMailer != null) participantMailer.meetingReady(owner[0], job.getMeetingId(), title[0]);
    }

    // ---- apoio ----

    private void progress(Job job, String step, int percent) {
        job.setStep(step);
        jobs.save(job);
        meetings.updateProgress(job.getMeetingId(), step, percent);
    }

    /** Apaga os arquivos temporários (WAV etc.), inclusive quando a etapa falha. */
    private static void deleteTree(Path dir) {
        if (dir == null) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // melhor esforço
        }
    }

    private static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) return null;
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
