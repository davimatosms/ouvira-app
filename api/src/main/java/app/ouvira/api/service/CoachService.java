package app.ouvira.api.service;

import app.ouvira.api.dto.CoachReportResponse;
import app.ouvira.api.dto.CoachReportResponse.FillerCount;
import app.ouvira.api.dto.CoachReportResponse.SpeakerCoach;
import app.ouvira.api.dto.CoachTrendsResponse;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.CoachReportRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Coach de fala: cálculo sob demanda (sem LLM) com cache em {@code coach_report}. Só quem é dono da reunião vê. */
@Service
public class CoachService {

    private static final Logger log = LoggerFactory.getLogger(CoachService.class);
    static final int TREND_MEETINGS = 10;
    private static final Set<String> SELF_NAMES = Set.of("eu", "eu mesmo", "eu mesma", "voce", "me", "mim");
    private static final TypeReference<List<SpeechCoach.SpeakerStats>> STATS_TYPE = new TypeReference<>() {};

    private final MeetingRepository meetings;
    private final SpeakerRepository speakers;
    private final SegmentRepository segments;
    private final AppUserRepository users;
    private final CoachReportRepository cache;
    private final ObjectMapper json;

    public CoachService(MeetingRepository meetings, SpeakerRepository speakers, SegmentRepository segments,
                        AppUserRepository users, CoachReportRepository cache, ObjectMapper json) {
        this.meetings = meetings;
        this.speakers = speakers;
        this.segments = segments;
        this.users = users;
        this.cache = cache;
        this.json = json;
    }

    @Transactional
    public CoachReportResponse report(long userId, long meetingId) {
        Meeting m = meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        if (!Meeting.DONE.equals(m.getStatus())) {
            throw new ConflictException("O coach fica disponível quando a reunião termina de processar.");
        }
        List<Speaker> speakerList = speakers.findByMeetingIdOrderByIdAsc(meetingId);
        List<SpeechCoach.SpeakerStats> stats = stats(m, speakerList);
        double totalTalk = stats.stream().mapToDouble(SpeechCoach.SpeakerStats::talkSeconds).sum();
        Map<String, SpeechCoach.SpeakerStats> byLabel = new LinkedHashMap<>();
        stats.forEach(s -> byLabel.put(s.speaker(), s));
        List<SpeakerCoach> out = new ArrayList<>();
        var responses = SpeakerPalette.toResponses(speakerList);
        for (var sp : responses) {
            SpeechCoach.SpeakerStats s = byLabel.get(sp.label());
            if (s == null) continue;   // falante sem fala transcrita
            out.add(new SpeakerCoach(sp.label(), sp.name(), sp.color(), s.talkSeconds(),
                    totalTalk > 0 ? Math.round(s.talkSeconds() / totalTalk * 1000.0) / 10.0 : 0,
                    s.words(), s.wordsPerMinute(),
                    s.fillers().stream().map(f -> new FillerCount(f.term(), f.count())).toList(),
                    s.fillerTotal(), s.fillersPerMinute(), s.longestMonologueSec(),
                    s.interruptionsMade(), s.interruptionsReceived()));
        }
        return new CoachReportResponse(meetingId, m.getDurationS(), out);
    }

    @Transactional
    public CoachTrendsResponse trends(long userId) {
        AppUser user = users.findById(userId).orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
        List<Meeting> recent = meetings.findTop10ByOwnerIdAndStatusOrderByCreatedAtDescIdDesc(userId, Meeting.DONE);

        List<CoachTrendsResponse.Item> items = new ArrayList<>();
        List<SpeechCoach.SpeakerStats> mine = new ArrayList<>();
        List<SpeechCoach.SpeakerStats> everyone = new ArrayList<>();
        for (Meeting m : recent) {
            List<Speaker> speakerList = speakers.findByMeetingIdOrderByIdAsc(m.getId());
            List<SpeechCoach.SpeakerStats> stats = stats(m, speakerList);
            if (stats.isEmpty()) continue;
            everyone.addAll(stats);
            Optional<Speaker> me = speakerList.stream().filter(s -> isMe(user, s)).findFirst();
            Optional<SpeechCoach.SpeakerStats> mineStats = me.flatMap(s ->
                    stats.stream().filter(x -> x.speaker().equals(s.getLabel())).findFirst());
            mineStats.ifPresent(mine::add);
            SpeechCoach.SpeakerStats shown = mineStats.orElseGet(() -> average(stats));
            items.add(new CoachTrendsResponse.Item(m.getId(), m.getTitle(), m.getCreatedAt(), mineStats.isPresent(),
                    mineStats.isPresent() ? me.get().getDisplayName() : null, shown.wordsPerMinute(),
                    shown.fillersPerMinute(), shown.longestMonologueSec(), shown.interruptionsMade(),
                    shown.interruptionsReceived()));
        }

        boolean identified = !mine.isEmpty();
        List<SpeechCoach.SpeakerStats> base = identified ? mine : everyone;
        String note;
        if (items.isEmpty()) {
            note = "Ainda não há reuniões processadas para calcular as médias.";
        } else if (identified) {
            note = mine.size() == items.size()
                    ? "Médias do falante identificado como você nas últimas " + items.size() + " reuniões."
                    : "Médias do falante identificado como você em " + mine.size() + " de " + items.size()
                    + " reuniões. Nas outras, renomeie seu falante com o seu nome.";
        } else {
            note = "Não encontramos um falante com o seu nome, então estas são as médias gerais de todos os falantes. "
                    + "Renomeie seu falante nas reuniões com o seu nome para ver só as suas.";
        }
        double n = base.size();
        CoachTrendsResponse.Averages avg = base.isEmpty() ? new CoachTrendsResponse.Averages(0, 0, 0, 0, 0)
                : new CoachTrendsResponse.Averages(
                        round1(base.stream().mapToDouble(SpeechCoach.SpeakerStats::wordsPerMinute).sum() / n),
                        round1(base.stream().mapToDouble(SpeechCoach.SpeakerStats::fillersPerMinute).sum() / n),
                        round1(base.stream().mapToDouble(SpeechCoach.SpeakerStats::longestMonologueSec).sum() / n),
                        round1(base.stream().mapToInt(SpeechCoach.SpeakerStats::interruptionsMade).sum() / n),
                        round1(base.stream().mapToInt(SpeechCoach.SpeakerStats::interruptionsReceived).sum() / n));
        Map<String, Integer> terms = new LinkedHashMap<>();
        base.forEach(s -> s.fillers().forEach(f -> terms.merge(f.term(), f.count(), Integer::sum)));
        List<FillerCount> top = terms.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(5).map(e -> new FillerCount(e.getKey(), e.getValue())).toList();
        return new CoachTrendsResponse(identified ? "voce" : "geral", note, items.size(), mine.size(), avg, top, items);
    }

    /** Estatísticas por rótulo de falante: do cache, se a versão das regras é a atual; senão recalcula e guarda. */
    private List<SpeechCoach.SpeakerStats> stats(Meeting m, List<Speaker> speakerList) {
        Optional<CoachReportRepository.Cached> hit = cache.find(m.getId());
        if (hit.isPresent() && hit.get().version() == SpeechCoach.VERSION) {
            try {
                return json.readValue(hit.get().json(), STATS_TYPE);
            } catch (JsonProcessingException e) {
                log.warn("Cache do coach ilegível na reunião {}; recalculando.", m.getId());
            }
        }
        Map<Long, String> labels = new LinkedHashMap<>();
        speakerList.forEach(s -> labels.put(s.getId(), s.getLabel()));
        List<SpeechCoach.Turn> turns = new ArrayList<>();
        for (Segment s : segments.findByMeetingIdOrderByStartMsAsc(m.getId())) {
            String label = labels.get(s.getSpeakerId());
            if (label != null) turns.add(new SpeechCoach.Turn(label, s.getStartMs(), s.getEndMs(), s.getText()));
        }
        List<SpeechCoach.SpeakerStats> stats = SpeechCoach.analyze(turns);
        try {
            cache.save(m.getId(), SpeechCoach.VERSION, json.writeValueAsString(stats));
        } catch (JsonProcessingException e) {
            log.warn("Não consegui guardar o coach da reunião {}.", m.getId());
        }
        return stats;
    }

    /** O falante é o próprio usuário se o nome dado a ele bate com o nome ou com o começo do e-mail da conta. */
    static boolean isMe(AppUser user, Speaker speaker) {
        String display = norm(speaker.getDisplayName());
        if (display.isEmpty()) return false;
        if (SELF_NAMES.contains(display)) return true;
        String name = norm(user.getName());
        String emailName = norm(user.getEmail() == null ? "" : user.getEmail().split("@")[0].replaceAll("[._\\-+0-9]+", " "));
        if (display.equals(name) || display.equals(emailName)) return true;
        // "Ana" para a conta "Ana Souza": só quando o nome dado é uma palavra só e é o primeiro nome.
        if (!display.contains(" ")) {
            return display.equals(firstWord(name)) || display.equals(firstWord(emailName));
        }
        return false;
    }

    private static String firstWord(String s) {
        int i = s.indexOf(' ');
        return i < 0 ? s : s.substring(0, i);
    }

    static String norm(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    /** Média simples dos falantes de uma reunião (usada só para mostrar a reunião quando não achamos o usuário). */
    private static SpeechCoach.SpeakerStats average(List<SpeechCoach.SpeakerStats> stats) {
        double n = stats.size();
        return new SpeechCoach.SpeakerStats("media", 0, 0,
                round1(stats.stream().mapToDouble(SpeechCoach.SpeakerStats::wordsPerMinute).sum() / n), List.of(), 0,
                round1(stats.stream().mapToDouble(SpeechCoach.SpeakerStats::fillersPerMinute).sum() / n),
                round1(stats.stream().mapToDouble(SpeechCoach.SpeakerStats::longestMonologueSec).max().orElse(0)),
                (int) Math.round(stats.stream().mapToInt(SpeechCoach.SpeakerStats::interruptionsMade).sum() / n),
                (int) Math.round(stats.stream().mapToInt(SpeechCoach.SpeakerStats::interruptionsReceived).sum() / n));
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
