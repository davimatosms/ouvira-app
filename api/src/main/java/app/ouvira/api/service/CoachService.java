package app.ouvira.api.service;

import app.ouvira.api.dto.CoachReportResponse;
import app.ouvira.api.dto.CoachReportResponse.FillerCount;
import app.ouvira.api.dto.CoachReportResponse.SpeakerCoach;
import app.ouvira.api.dto.CoachTrendsResponse;
import app.ouvira.api.dto.CoachWeeklyTrendsResponse;
import app.ouvira.api.dto.MeetingInsightsResponse;
import app.ouvira.api.dto.MeetingSentiment;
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
import app.ouvira.api.repository.SummaryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
    private final MeetingAccess access;
    private final SummaryRepository summaries;

    public CoachService(MeetingRepository meetings, SpeakerRepository speakers, SegmentRepository segments,
                        AppUserRepository users, CoachReportRepository cache, ObjectMapper json,
                        MeetingAccess access, SummaryRepository summaries) {
        this.access = access;
        this.summaries = summaries;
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

    /**
     * Sentimento e engajamento da reunião. A dona vê tudo, por falante. Membro de equipe com quem a reunião foi
     * compartilhada vê só os agregados (clima, tópicos, engajamento da reunião) e, se houver um falante com o
     * nome dele, a própria linha: ninguém vê a nota de engajamento ou o sentimento de um colega.
     */
    @Transactional
    public MeetingInsightsResponse insights(long userId, long meetingId) {
        Meeting m = access.readable(userId, meetingId);
        if (!Meeting.DONE.equals(m.getStatus())) {
            throw new ConflictException("O clima da reunião fica disponível quando ela termina de processar.");
        }
        boolean owner = m.getOwnerId() != null && m.getOwnerId() == userId;
        AppUser user = users.findById(userId).orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
        List<Speaker> speakerList = speakers.findByMeetingIdOrderByIdAsc(meetingId);
        List<SpeechCoach.SpeakerStats> stats = stats(m, speakerList);
        MeetingSentiment sentiment = summaries.findById(meetingId).map(s -> s.getSentiment()).orElse(null);
        Map<String, SpeechCoach.SpeakerStats> byLabel = new LinkedHashMap<>();
        stats.forEach(s -> byLabel.put(s.speaker(), s));
        Map<Integer, MeetingSentiment.Mood> moods = new LinkedHashMap<>();
        if (sentiment != null) {
            sentiment.speakers().forEach(s ->
                    moods.put(s.speaker(), new MeetingSentiment.Mood(s.label(), s.score(), s.reason())));
        }

        List<MeetingInsightsResponse.SpeakerInsight> out = new ArrayList<>();
        var responses = SpeakerPalette.toResponses(speakerList);
        for (int i = 0; i < speakerList.size(); i++) {
            Speaker sp = speakerList.get(i);
            var resp = responses.get(i);
            SpeechCoach.SpeakerStats s = byLabel.get(sp.getLabel());
            if (!owner && !isMe(user, sp)) continue;
            MeetingSentiment.Mood mood = moods.get(i + 1);
            if (s == null && mood == null) continue;
            MeetingInsightsResponse.SpeakerEngagement eng = null;
            if (s != null && s.engagement() != null) {
                var e = s.engagement();
                eng = new MeetingInsightsResponse.SpeakerEngagement(e.score(), e.questions(), e.turns(),
                        e.acknowledgments(), e.avgResponseSec(), Math.round(e.talkShare() * 1000.0) / 10.0, e.reasons());
            }
            out.add(new MeetingInsightsResponse.SpeakerInsight(resp.label(), resp.name(), resp.color(), mood, eng));
        }
        var me = SpeechCoach.meetingEngagement(stats);
        String note = owner
                ? "Estimativas a partir do que foi dito, sem vídeo. Ironia e o silêncio de quem só ouve não aparecem."
                : "Você vê o clima e o engajamento da reunião como um todo e, se houver um falante com o seu nome, "
                + "os seus números. Os dos colegas ficam só com quem gravou.";
        return new MeetingInsightsResponse(meetingId, owner, sentiment == null ? null : sentiment.tone(),
                sentiment == null ? List.of() : sentiment.topics(),
                new MeetingInsightsResponse.MeetingEngagement(me.score(), me.level(), me.reasons()), out, note);
    }

    static final int MAX_WEEKS = 52;
    static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    /**
     * Coaching Trends: série semanal (segunda a domingo, horário de Brasília) das últimas {@code weeks} semanas.
     * Antes da consulta, atualiza o cache do coach das reuniões do período que ainda estão em versão antiga.
     */
    @Transactional
    public CoachWeeklyTrendsResponse weeklyTrends(long userId, int weeks) {
        int w = Math.max(1, Math.min(MAX_WEEKS, weeks));
        AppUser user = users.findById(userId).orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
        LocalDate firstWeek = firstWeek(LocalDate.now(ZONE), w);
        OffsetDateTime from = firstWeek.atStartOfDay(ZONE).toOffsetDateTime();
        for (Meeting m : meetings.findByOwnerIdAndStatusAndCreatedAtGreaterThanEqual(userId, Meeting.DONE, from)) {
            stats(m, speakers.findByMeetingIdOrderByIdAsc(m.getId()));   // recalcula o que estiver desatualizado
        }
        Set<String> exact = new LinkedHashSet<>();
        Set<String> first = new LinkedHashSet<>();
        selfNames(user, exact, first);
        var rows = cache.weekly(userId, from, SpeechCoach.VERSION, List.copyOf(exact), List.copyOf(first));
        return buildWeekly(w, firstWeek, rows);
    }

    static LocalDate firstWeek(LocalDate today, int weeks) {
        return today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeks - 1L);
    }

    /** Completa as semanas sem reunião com linhas vazias, da mais antiga para a mais nova. */
    static CoachWeeklyTrendsResponse buildWeekly(int weeks, LocalDate firstWeek,
                                                 List<CoachReportRepository.WeekRow> rows) {
        Map<LocalDate, CoachReportRepository.WeekRow> byWeek = new LinkedHashMap<>();
        rows.forEach(r -> byWeek.put(r.weekStart(), r));
        List<CoachWeeklyTrendsResponse.Week> series = new ArrayList<>();
        int meetingsTotal = 0, identifiedTotal = 0;
        for (int i = 0; i < weeks; i++) {
            LocalDate d = firstWeek.plusWeeks(i);
            var r = byWeek.get(d);
            if (r == null) {
                series.add(new CoachWeeklyTrendsResponse.Week(d, 0, 0, null, null, null, null, null, null));
            } else {
                meetingsTotal += r.meetings();
                identifiedTotal += r.identified();
                series.add(new CoachWeeklyTrendsResponse.Week(d, r.meetings(), r.identified(), r.wordsPerMinute(),
                        r.fillersPerMinute(), r.longestMonologueSec(), r.interruptionsMade(), r.engagement(),
                        r.sentiment()));
            }
        }
        String note;
        if (meetingsTotal == 0) {
            note = "Ainda não há reuniões processadas neste período.";
        } else if (identifiedTotal == meetingsTotal) {
            note = "Números do falante identificado como você em " + meetingsTotal + " reuniões.";
        } else {
            note = "Você foi identificado em " + identifiedTotal + " de " + meetingsTotal + " reuniões; nas outras, "
                    + "vale a média de todos. Renomeie seu falante com o seu nome para ver só os seus números.";
        }
        return new CoachWeeklyTrendsResponse(weeks, note, series);
    }

    /** Nomes (minúsculos, com e sem acento) que identificam o usuário, no mesmo critério de {@link #isMe}. */
    static void selfNames(AppUser user, Set<String> exact, Set<String> first) {
        String name = norm(user.getName());
        String emailName = norm(user.getEmail() == null ? ""
                : user.getEmail().split("@")[0].replaceAll("[._\\-+0-9]+", " "));
        exact.addAll(SELF_NAMES);
        for (String n : new String[]{name, emailName}) {
            if (!n.isEmpty()) {
                exact.add(n);
                first.add(firstWord(n));
            }
        }
        if (user.getName() != null && !user.getName().isBlank()) {
            String raw = user.getName().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
            exact.add(raw);
            first.add(firstWord(raw));
        }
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
                (int) Math.round(stats.stream().mapToInt(SpeechCoach.SpeakerStats::interruptionsReceived).sum() / n),
                null);
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
