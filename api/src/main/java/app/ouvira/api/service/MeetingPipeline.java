package app.ouvira.api.service;

import app.ouvira.api.dto.LlmMeetingResult;
import app.ouvira.api.exception.PermanentJobException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.Summary;
import app.ouvira.api.model.Task;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.provider.Diarizer;
import app.ouvira.api.provider.LlmClient;
import app.ouvira.api.provider.SpeakerSegment;
import app.ouvira.api.provider.SpeechToText;
import app.ouvira.api.provider.Transcript;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import app.ouvira.api.repository.UserUsageRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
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

    public static final int MAX_DURATION_SEC = 2 * 60 * 60;

    private final SpeechToText speechToText;
    private final Diarizer diarizer;
    private final LlmClient llm;
    private final AudioStorage storage;
    private final AudioConverter converter;
    private final MeetingRepository meetings;
    private final SpeakerRepository speakers;
    private final SegmentRepository segments;
    private final SummaryRepository summaries;
    private final TaskRepository tasks;
    private final JobQueueRepository jobs;
    private final UserUsageRepository usage;
    private final TransactionTemplate tx;

    public MeetingPipeline(SpeechToText speechToText, Diarizer diarizer, LlmClient llm, AudioStorage storage,
                           AudioConverter converter,
                           MeetingRepository meetings, SpeakerRepository speakers, SegmentRepository segments,
                           SummaryRepository summaries, TaskRepository tasks, JobQueueRepository jobs,
                           UserUsageRepository usage, PlatformTransactionManager txManager) {
        this.speechToText = speechToText;
        this.diarizer = diarizer;
        this.llm = llm;
        this.storage = storage;
        this.converter = converter;
        this.meetings = meetings;
        this.speakers = speakers;
        this.segments = segments;
        this.summaries = summaries;
        this.tasks = tasks;
        this.jobs = jobs;
        this.usage = usage;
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
                throw new PermanentJobException("A reunião passa de 2 horas, que é o limite por arquivo.");
            }
            Path wav = converter.toWav16kMono(audio, tmp);

            progress(job, "TRANSCRIBE", 15);
            Transcript transcript = transcribe(audio);

            progress(job, "DIARIZE", 45);
            List<SpeakerSegment> speakerSegments = diarize(wav);

            progress(job, "ALIGN", 60);
            List<Aligner.Turn> turns = align(transcript, speakerSegments);

            progress(job, "SUMMARIZE", 70);
            LlmMeetingResult result = summarize(turns);

            progress(job, "SAVE", 90);
            save(job.getMeetingId(), durationSec, turns, result);

            progress(job, "FINALIZE", 98);
            finish(job, durationSec);
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível criar a pasta temporária: " + e.getMessage(), e);
        } finally {
            deleteTree(tmp);
        }
    }

    // ---- etapas ----

    Path prepare(Job job) {
        if (!storage.exists(job.getAudioPath())) {
            throw new PermanentJobException("O áudio desta reunião não foi encontrado.");
        }
        return storage.resolve(job.getAudioPath());
    }

    Transcript transcribe(Path audio) {
        return speechToText.transcribe(audio, "pt");
    }

    List<SpeakerSegment> diarize(Path audio) {
        return diarizer.diarize(audio);
    }

    List<Aligner.Turn> align(Transcript transcript, List<SpeakerSegment> speakerSegments) {
        return Aligner.align(transcript, speakerSegments);
    }

    LlmMeetingResult summarize(List<Aligner.Turn> turns) {
        String transcriptText = turns.stream()
                .map(t -> t.speakerId() + ": " + t.text())
                .collect(Collectors.joining("\n"));
        String prompt = "Resuma a reunião abaixo em português do Brasil. Responda em JSON com "
                + "\"resumo\", \"decisoes\" (lista de textos) e \"tarefas\" (lista de {responsavel, tarefa, prazo}).\n\n"
                + transcriptText;
        return llm.structured(prompt, LlmMeetingResult.class);
    }

    /** Grava falantes, trechos, resumo e tarefas. Reprocessar substitui o resultado anterior. */
    void save(Long meetingId, int durationSec, List<Aligner.Turn> turns, LlmMeetingResult result) {
        tx.executeWithoutResult(status -> {
            tasks.deleteAllByMeeting(meetingId);
            segments.deleteAllByMeeting(meetingId);
            speakers.deleteAllByMeeting(meetingId);

            Map<String, Speaker> bySpeaker = new LinkedHashMap<>();
            for (Aligner.Turn turn : turns) {
                bySpeaker.computeIfAbsent(turn.speakerId(), label -> speakers.save(new Speaker(meetingId, label)));
            }
            List<Segment> rows = new ArrayList<>();
            for (Aligner.Turn turn : turns) {
                rows.add(new Segment(meetingId, bySpeaker.get(turn.speakerId()).getId(),
                        (int) turn.startMs(), (int) turn.endMs(), turn.text()));
            }
            segments.saveAll(rows);

            List<String> decisions = result.decisoes() == null ? List.of() : result.decisoes();
            Summary summary = summaries.findById(meetingId).orElse(null);
            if (summary == null) {
                summaries.save(new Summary(meetingId, result.resumo(), decisions, "ia"));
            } else {
                summary.replace(result.resumo(), decisions, "ia");
            }

            if (result.tarefas() != null) {
                for (LlmMeetingResult.TarefaDraft draft : result.tarefas()) {
                    if (draft.tarefa() == null || draft.tarefa().isBlank()) continue;
                    tasks.save(new Task(meetingId, draft.responsavel(), draft.tarefa().trim(),
                            parseDate(draft.prazo()), null));
                }
            }
            meetings.findById(meetingId).ifPresent(m -> m.setDurationS(durationSec));
        });
    }

    /** Marca DONE, soma o uso do mês e só então apaga o áudio. */
    void finish(Job job, int durationSec) {
        String audioKey = job.getAudioPath();
        tx.executeWithoutResult(status -> {
            Meeting meeting = meetings.findById(job.getMeetingId()).orElseThrow();
            meeting.setStatus(Meeting.DONE);
            meeting.setStep("DONE");
            meeting.setProgress(100);
            meeting.setError(null);
            usage.addSeconds(meeting.getOwnerId(), durationSec);

            Job fresh = jobs.findById(job.getId()).orElseThrow();
            fresh.setStatus(Job.DONE);
            fresh.setStep("DONE");
            fresh.setError(null);
            fresh.setLockedAt(null);
            fresh.setAudioPath(null);
        });
        storage.delete(audioKey);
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
