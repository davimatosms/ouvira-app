package app.ouvira.api.service;

import app.ouvira.api.provider.TranscriptsForgotten;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import app.ouvira.api.dto.MeetingDetailResponse;
import app.ouvira.api.dto.MeetingStatusEvent;
import app.ouvira.api.dto.MeetingSummaryResponse;
import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.dto.SegmentResponse;
import app.ouvira.api.dto.SpeakerResponse;
import app.ouvira.api.dto.TopicResponse;
import app.ouvira.api.dto.UpdateMeetingRequest;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.MeetingErrorCode;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.Summary;
import app.ouvira.api.model.Task;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.repository.AskHistoryRepository;
import app.ouvira.api.repository.JobQueueRepository;
import app.ouvira.api.repository.BotSessionRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import app.ouvira.api.dto.MeetingPage;
import app.ouvira.api.exception.BadRequestException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MeetingService {

    private final MeetingRepository meetings;
    private final SpeakerRepository speakers;
    private final SegmentRepository segments;
    private final SummaryRepository summaries;
    private final TaskRepository tasks;
    private final JobQueueRepository jobs;
    private final AudioStorage storage;
    private final QueueService queue;
    private final PlanService plans;
    private final AskHistoryRepository askHistory;
    private final BotSessionRepository botSessions;
    private final app.ouvira.api.repository.BotSettingsRepository botSettings;
    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();
    private static final com.fasterxml.jackson.core.type.TypeReference<List<String>> NAMES =
            new com.fasterxml.jackson.core.type.TypeReference<>() {};

    public MeetingService(MeetingRepository meetings, SpeakerRepository speakers, SegmentRepository segments,
                          SummaryRepository summaries, TaskRepository tasks, JobQueueRepository jobs,
                          AudioStorage storage, QueueService queue, PlanService plans,
                          AskHistoryRepository askHistory, BotSessionRepository botSessions,
                          app.ouvira.api.repository.BotSettingsRepository botSettings) {
        this.meetings = meetings;
        this.botSessions = botSessions;
        this.botSettings = botSettings;
        this.speakers = speakers;
        this.segments = segments;
        this.summaries = summaries;
        this.tasks = tasks;
        this.jobs = jobs;
        this.storage = storage;
        this.queue = queue;
        this.plans = plans;
        this.askHistory = askHistory;
    }

    @Transactional(readOnly = true)
    public List<MeetingSummaryResponse> list(long userId, String q, String status) {
        String query = normQ(q);
        return summaries(meetings.search(userId, MeetingRepository.contains(query), normStatus(status)), query);
    }

    static final int DEFAULT_PAGE = 50;
    static final int MAX_PAGE = 100;
    private static final OffsetDateTime NO_CURSOR = OffsetDateTime.parse("9999-12-31T00:00:00Z");

    /**
     * Uma página da lista (#186): até {@code limit} reuniões (padrão 50, máximo 100), mais novas primeiro,
     * depois da reunião {@code before} (id público da última da página anterior).
     */
    @Transactional(readOnly = true)
    public MeetingPage page(long userId, String q, String status, Integer limit, String before) {
        int size = limit == null ? DEFAULT_PAGE : limit;
        if (size < 1 || size > MAX_PAGE) {
            throw new BadRequestException("O limite precisa estar entre 1 e " + MAX_PAGE + ".");
        }
        OffsetDateTime beforeAt = NO_CURSOR;
        long beforeId = Long.MAX_VALUE;
        if (before != null && !before.isBlank()) {
            Meeting cursor = cursorOf(userId, before.trim());
            beforeAt = cursor.getCreatedAt();
            beforeId = cursor.getId();
        }
        String query = normQ(q);
        List<Meeting> found = meetings.searchPage(userId, MeetingRepository.contains(query), normStatus(status), beforeAt, beforeId,
                PageRequest.of(0, size + 1));
        boolean more = found.size() > size;
        List<Meeting> pageItems = more ? found.subList(0, size) : found;
        return new MeetingPage(summaries(pageItems, query), more ? pageItems.get(size - 1).getPublicId() : null);
    }

    private Meeting cursorOf(long userId, String before) {
        try {
            if (before.length() == 36) {
                var m = meetings.findByPublicIdAndOwnerId(UUID.fromString(before), userId);
                if (m.isPresent()) return m.get();
            }
        } catch (IllegalArgumentException ignored) {
            // cai no erro abaixo
        }
        throw new BadRequestException("Cursor de paginação inválido. Comece a lista de novo.");
    }

    private static String normQ(String q) {
        return q == null ? "" : q.trim();
    }

    private static String normStatus(String status) {
        return status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
    }

    private List<MeetingSummaryResponse> summaries(List<Meeting> found, String query) {
        if (found.isEmpty()) return List.of();
        Map<Long, String> snippets = snippets(found, query);
        Map<Long, List<Speaker>> byMeeting = new LinkedHashMap<>();
        for (Speaker s : speakers.findByMeetingIdInOrderByIdAsc(found.stream().map(Meeting::getId).toList())) {
            byMeeting.computeIfAbsent(s.getMeetingId(), k -> new ArrayList<>()).add(s);
        }
        return found.stream()
                .map(m -> new MeetingSummaryResponse(m.getPublicId(), m.getTitle(), m.getType(), m.getDurationS(),
                        m.getCreatedAt(), m.getStatus(),
                        SpeakerPalette.toResponses(byMeeting.getOrDefault(m.getId(), List.of())), m.getSource(),
                        snippets.get(m.getId())))
                .toList();
    }

    /**
     * Trecho em volta da busca para as reuniões cujo título não contém {@code query} (#244): procura no resumo,
     * nas decisões, nas tarefas e na transcrição, nessa ordem.
     */
    private Map<Long, String> snippets(List<Meeting> found, String query) {
        Map<Long, String> out = new HashMap<>();
        if (query.isEmpty()) return out;
        List<Long> ids = found.stream().filter(m -> !Snippets.contains(m.getTitle(), query)).map(Meeting::getId).toList();
        if (ids.isEmpty()) return out;
        for (Summary s : summaries.findAllById(ids)) {
            String hit = Snippets.around(s.getSummaryMd(), query);
            if (hit == null && s.getDecisions() != null) {
                for (String d : s.getDecisions()) {
                    hit = Snippets.around(d, query);
                    if (hit != null) break;
                }
            }
            if (hit != null) out.put(s.getMeetingId(), hit);
        }
        for (Task t : tasks.findByMeetingIdInOrderByIdAsc(ids)) {
            if (!out.containsKey(t.getMeetingId())) {
                String hit = Snippets.around(t.getDescription(), query);
                if (hit != null) out.put(t.getMeetingId(), hit);
            }
        }
        List<Long> rest = ids.stream().filter(id -> !out.containsKey(id)).toList();
        if (!rest.isEmpty()) {
            for (Segment sg : segments.findMatching(rest, MeetingRepository.contains(query))) {
                out.computeIfAbsent(sg.getMeetingId(), k -> Snippets.around(sg.getText(), query));
            }
        }
        return out;
    }

    @Transactional(readOnly = true)
    public MeetingDetailResponse get(long userId, long id) {
        // Leitura: a dona ou membro de equipe com a qual a reunião foi compartilhada (ver MeetingAccess).
        Meeting own = meetings.findByIdAndOwnerId(id, userId).orElse(null);
        if (own != null) return detail(own, true);
        return detail(meetings.findSharedWithMember(id, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada.")), false);
    }

    @Transactional
    public MeetingDetailResponse update(long userId, long id, UpdateMeetingRequest request) {
        Meeting meeting = find(userId, id);
        if (request.title() != null && !request.title().isBlank()) {
            meeting.setTitle(request.title().trim());
        }
        if (request.summary() != null) {
            Summary summary = summaries.findById(id).orElse(null);
            if (summary == null) {
                summaries.save(new Summary(id, request.summary(), List.of(), "manual"));
            } else {
                summary.setSummaryMd(request.summary());
            }
        }
        if (request.speakers() != null) {
            List<Speaker> current = speakers.findByMeetingIdOrderByIdAsc(id);
            List<SpeakerResponse> before = SpeakerPalette.toResponses(current);
            for (UpdateMeetingRequest.SpeakerRename rename : request.speakers()) {
                current.stream().filter(s -> s.getLabel().equals(rename.label())).findFirst().ifPresent(s ->
                        s.setDisplayName(SpeakerPalette.realName(rename.name())));
            }
            renameTaskOwners(id, current, before, mergeSameName(id, current));
        }
        return detail(meeting, true);
    }

    /**
     * Dois falantes com o mesmo nome são a mesma pessoa (#444: a diarização separa a mesma voz quando ela muda de idioma).
     * As falas passam para o primeiro falante com aquele nome e os outros saem da reunião. Nome comparado sem maiúsculas
     * e sem espaços nas pontas.
     */
    private Map<Speaker, Speaker> mergeSameName(long meetingId, List<Speaker> current) {
        Map<Speaker, Speaker> mergedInto = new java.util.HashMap<>();
        Map<String, Speaker> first = new LinkedHashMap<>();
        for (Speaker s : current) {
            String name = SpeakerPalette.realName(s.getDisplayName());
            if (name == null) continue;
            String key = name.toLowerCase(Locale.ROOT);
            Speaker keep = first.putIfAbsent(key, s);
            if (keep == null) continue;
            segments.moveSpeaker(meetingId, s.getId(), keep.getId());
            speakers.delete(s);
            mergedInto.put(s, keep);
        }
        return mergedInto;
    }

    /**
     * O responsável de uma tarefa é texto: quem era o nome exibido de um falante (ou o rótulo) passa a ter o nome novo
     * (#519). Juntar falantes muda o "Falante N" dos seguintes, por isso o mapa antigo→novo é montado inteiro antes e
     * aplicado de uma vez, sem troca em cadeia. Outro responsável fica como está.
     */
    private void renameTaskOwners(long meetingId, List<Speaker> current, List<SpeakerResponse> before,
                                  Map<Speaker, Speaker> mergedInto) {
        List<Speaker> kept = current.stream().filter(s -> !mergedInto.containsKey(s)).toList();
        List<SpeakerResponse> after = SpeakerPalette.toResponses(kept);
        Map<String, String> renamed = new java.util.HashMap<>();
        for (int i = 0; i < current.size(); i++) {
            Speaker s = current.get(i);
            String name = after.get(kept.indexOf(mergedInto.getOrDefault(s, s))).name();
            if (name.equals(before.get(i).name())) continue;
            renamed.put(before.get(i).name(), name);
            renamed.put(s.getLabel(), name);
        }
        if (renamed.isEmpty()) return;
        for (Task t : tasks.findByMeetingIdOrderByIdAsc(meetingId)) {
            String name = t.getAssignee() == null ? null : renamed.get(t.getAssignee());
            if (name != null) t.setAssignee(name);
        }
    }

    private ApplicationEventPublisher events = event -> {};

    @Autowired
    void setEvents(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Transactional
    public void delete(long userId, long id) {
        Meeting meeting = find(userId, id);
        for (Job job : jobs.findByMeetingId(id)) {
            storage.delete(job.getAudioPath());
        }
        storage.delete(meeting.getAudioPath());
        // As respostas do Perguntar guardam trechos literais da reunião: saem junto com ela.
        askHistory.deleteCitingMeeting(userId, id, meeting.getPublicId());
        // Falhou por erro nosso: apagar e mandar de novo não gasta o limite do dia.
        if (!Meeting.FAILED.equals(meeting.getStatus())) jobs.keepDailyUsage(id);
        meetings.delete(meeting);
        events.publishEvent(new TranscriptsForgotten(id));
    }

    @Transactional
    public QueueResponse reprocess(long userId, long id) {
        Meeting meeting = find(userId, id);
        if (!Meeting.FAILED.equals(meeting.getStatus())) {
            throw new ConflictException("Só dá para reprocessar reuniões que falharam.");
        }
        Job job = jobs.findFirstByMeetingIdOrderByIdDesc(id)
                .orElseThrow(() -> new ConflictException("Não há o que reprocessar nesta reunião."));
        if (!storage.exists(job.getAudioPath())) {
            throw new ConflictException("O áudio desta reunião já foi apagado. Envie o arquivo de novo.");
        }
        job.setStatus(Job.QUEUED);
        job.setStep("PREPARE");
        job.setAttempts(0);
        job.setError(null);
        job.setLockedAt(null);
        job.setRunAfter(OffsetDateTime.now());
        meeting.setStatus(Meeting.QUEUED);
        meeting.setStep(null);
        meeting.setProgress(0);
        meeting.setError(null);
        meeting.setErrorCode(null);
        jobs.save(job);
        return queue.info(meeting, job);
    }

    @Transactional(readOnly = true)
    public MeetingStatusEvent status(long userId, long id) {
        Meeting m = find(userId, id);
        QueueResponse q = queueOf(m);
        return new MeetingStatusEvent(m.getStatus(), m.getStep(), m.getProgress(),
                q == null ? null : q.queuePosition(), q == null ? null : q.etaText(), failureCode(m));
    }

    private Meeting find(long userId, long id) {
        return meetings.findByIdAndOwnerId(id, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
    }

    /** Posição e previsão reais, só enquanto a reunião está na fila ou processando. */
    private QueueResponse queueOf(Meeting m) {
        if (!Meeting.QUEUED.equals(m.getStatus()) && !Meeting.PROCESSING.equals(m.getStatus())) return null;
        return jobs.findFirstByMeetingIdOrderByIdDesc(m.getId()).map(job -> queue.info(m, job)).orElse(null);
    }

    private MeetingDetailResponse detail(Meeting m, boolean mine) {
        QueueResponse q = queueOf(m);
        List<Speaker> speakerList = speakers.findByMeetingIdOrderByIdAsc(m.getId());
        List<SpeakerResponse> speakerResponses = SpeakerPalette.toResponses(speakerList);
        Map<Long, String> labels = new LinkedHashMap<>();
        speakerList.forEach(s -> labels.put(s.getId(), s.getLabel()));
        List<SegmentResponse> segmentResponses = new ArrayList<>();
        List<Segment> segmentList = segments.findByMeetingIdOrderByStartMsAsc(m.getId());
        for (Segment s : segmentList) {
            segmentResponses.add(new SegmentResponse(labels.get(s.getSpeakerId()),
                    s.getStartMs() / 1000, s.getEndMs() / 1000, s.getText()));
        }
        Summary summary = summaries.findById(m.getId()).orElse(null);
        // Áudio só da dona: membro de equipe não vê nem o prazo.
        boolean audio = mine && m.hasAudio(OffsetDateTime.now());
        return new MeetingDetailResponse(m.getPublicId(), m.getTitle(), m.getType(), m.getStatus(), m.getDurationS(),
                m.getCreatedAt(), speakerResponses, segmentResponses,
                summary == null ? null : summary.getSummaryMd(),
                summary == null ? List.of() : List.copyOf(summary.getDecisions()),
                tasks.findByMeetingIdOrderByIdAsc(m.getId()).stream()
                        .map(t -> TaskService.toResponse(t, m)).toList(),
                q == null ? null : q.queuePosition(), q == null ? null : q.etaText(), failureCode(m),
                audio, audio ? m.getAudioExpiresAt() : null,
                summary == null ? List.of() : summary.getTopics().stream()
                        .map(t -> new TopicResponse(t.title(), t.startSec(), t.endSec())).toList(),
                summary == null ? List.of() : List.copyOf(summary.getOpenQuestions()),
                SpeakerStats.compute(speakerList, segmentList), mine,
                audio && plans.has(m.getOwnerId(), app.ouvira.api.model.Entitlement.AUDIO_REPLAY),
                mine ? participants(m.getId(), m.getOwnerId()) : List.of());
    }

    /**
     * Nomes que o robô viu na chamada (#454), para sugerir no lugar de "Falante N". Só para a dona: em reunião
     * compartilhada e no link público a lista fica vazia. Sem repetir (maiúsculas não contam) e sem o robô, nem
     * com o nome padrão nem com o nome que a dona deu a ele nas configurações.
     */
    List<String> participants(long meetingId, Long ownerId) {
        Map<String, String> out = new LinkedHashMap<>();
        java.util.Set<String> robot = new java.util.HashSet<>();
        robot.add(app.ouvira.api.model.BotSettings.DEFAULT_NAME.toLowerCase(Locale.ROOT));
        if (ownerId != null) {
            botSettings.findById(ownerId).map(app.ouvira.api.model.BotSettings::getBotName)
                    .map(n -> n.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT))
                    .ifPresent(robot::add);
        }
        for (app.ouvira.api.model.BotSession s : botSessions.findByMeetingId(meetingId)) {
            String raw = s.getParticipantsJson();
            if (raw == null || raw.isBlank()) continue;
            List<String> names;
            try {
                names = JSON.readValue(raw, NAMES);
            } catch (Exception e) {
                continue;
            }
            if (names == null) continue;
            for (String n : names) {
                if (n == null) continue;
                String name = n.strip().replaceAll("\\s+", " ");
                String key = name.toLowerCase(Locale.ROOT);
                if (name.isEmpty() || robot.contains(key)) continue;
                out.putIfAbsent(key, name);
            }
        }
        return List.copyOf(out.values());
    }

    /** {@code errorCode} só quando a reunião falhou; falha antiga sem código vira {@code INTERNAL}. */
    static MeetingErrorCode failureCode(Meeting m) {
        if (!Meeting.FAILED.equals(m.getStatus())) return null;
        return m.getErrorCode() == null ? MeetingErrorCode.INTERNAL : m.getErrorCode();
    }
}
