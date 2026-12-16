package app.ouvira.api.service;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Summary;
import app.ouvira.api.model.Task;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Resumo da semana: às sextas, 17h (fuso {@code OUVIRA_TIMEZONE}), quem teve reuniões prontas nos últimos 7 dias
 * e não desligou {@code weeklyEmail} recebe a lista de reuniões, as decisões e as tarefas em aberto.
 * {@code weekly_sent_at} impede um segundo envio na mesma semana (reinício da API, disparo duplicado).
 */
@Service
public class WeeklyDigestService {

    private static final Logger log = LoggerFactory.getLogger(WeeklyDigestService.class);

    static final Duration WINDOW = Duration.ofDays(7);
    static final Duration MIN_GAP = Duration.ofDays(5);
    static final int MAX_DECISIONS = 15;
    static final int MAX_TASKS = 20;

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final AppUserRepository users;
    private final MeetingRepository meetings;
    private final SummaryRepository summaries;
    private final TaskRepository tasks;
    private final EmailSender email;
    private final UnsubscribeTokens tokens;
    private final Clock clock;
    private final ZoneId zone;
    private final String appUrl;
    private final String apiUrl;
    private final boolean enabled;

    public WeeklyDigestService(AppUserRepository users, MeetingRepository meetings, SummaryRepository summaries,
                               TaskRepository tasks, EmailSender email, UnsubscribeTokens tokens, Clock clock,
                               @Value("${ouvira.timezone:America/Sao_Paulo}") String zone,
                               @Value("${ouvira.app-url:http://localhost:3000}") String appUrl,
                               @Value("${ouvira.waitlist.confirm-base-url:http://localhost:8080}") String apiUrl,
                               @Value("${ouvira.weekly.enabled:true}") boolean enabled) {
        this.users = users;
        this.meetings = meetings;
        this.summaries = summaries;
        this.tasks = tasks;
        this.email = email;
        this.tokens = tokens;
        this.clock = clock;
        this.zone = ZoneId.of(zone);
        this.appUrl = appUrl.replaceAll("/+$", "");
        this.apiUrl = apiUrl.replaceAll("/+$", "");
        this.enabled = enabled;
    }

    /** Sextas, 17h no fuso configurado. */
    @Scheduled(cron = "0 0 17 * * FRI", zone = "${ouvira.timezone:America/Sao_Paulo}")
    public void scheduled() {
        if (!enabled) return;
        int sent = sendAll();
        log.info("Resumo da semana enviado para {} pessoa(s)", sent);
    }

    /** Envia para todos os que têm reunião na janela. Devolve quantos e-mails saíram. */
    public int sendAll() {
        Instant now = clock.instant();
        Instant from = now.minus(WINDOW);
        List<Meeting> week = meetings.findDoneBetween(from.atZone(zone).toOffsetDateTime(), now.atZone(zone).toOffsetDateTime());
        Map<Long, List<Meeting>> byOwner = week.stream()
                .collect(Collectors.groupingBy(Meeting::getOwnerId, LinkedHashMap::new, Collectors.toList()));

        int sent = 0;
        for (Map.Entry<Long, List<Meeting>> entry : byOwner.entrySet()) {
            try {
                if (sendTo(entry.getKey(), entry.getValue(), now)) sent++;
            } catch (RuntimeException e) {
                log.warn("Não foi possível enviar o resumo da semana ao usuário {}: {}", entry.getKey(), e.getMessage());
            }
        }
        return sent;
    }

    private boolean sendTo(long userId, List<Meeting> userMeetings, Instant now) {
        AppUser user = users.findById(userId).orElse(null);
        if (user == null || !user.isWeeklyEmail()) return false;
        if (user.getWeeklySentAt() != null && user.getWeeklySentAt().isAfter(now.minus(MIN_GAP))) return false;

        email.sendWeeklyDigest(user.getEmail(), digest(userId, userMeetings));
        user.setWeeklySentAt(now);
        users.save(user);
        return true;
    }

    WeeklyDigest digest(long userId, List<Meeting> userMeetings) {
        List<Long> ids = userMeetings.stream().map(Meeting::getId).toList();
        Map<Long, String> titles = new LinkedHashMap<>();
        for (Meeting m : userMeetings) titles.put(m.getId(), title(m));

        List<WeeklyDigest.Meeting> items = new ArrayList<>();
        for (Meeting m : userMeetings) {
            items.add(new WeeklyDigest.Meeting(title(m), dateLabel(m),
                    appUrl + "/app/reuniao?id=" + m.getPublicId()));
        }

        Map<Long, Summary> summaryById = summaries.findAllById(ids).stream()
                .collect(Collectors.toMap(Summary::getMeetingId, s -> s));
        List<WeeklyDigest.Decision> decisions = new ArrayList<>();
        for (Meeting m : userMeetings) {
            Summary s = summaryById.get(m.getId());
            if (s == null) continue;
            for (String d : s.getDecisions()) {
                if (decisions.size() < MAX_DECISIONS) decisions.add(new WeeklyDigest.Decision(titles.get(m.getId()), d));
            }
        }

        List<WeeklyDigest.Task> open = new ArrayList<>();
        for (Task t : tasks.findByMeetingIdInOrderByIdAsc(ids)) {
            if (t.isDone() || open.size() >= MAX_TASKS) continue;
            open.add(new WeeklyDigest.Task(t.getDescription(), t.getAssignee(),
                    t.getDueDate() == null ? null : t.getDueDate().toString(), titles.get(t.getMeetingId())));
        }

        String unsubscribe = apiUrl + "/api/public/unsubscribe?token=" + tokens.issue(userId);
        return new WeeklyDigest("nesta semana", items, decisions, open, appUrl + "/app", unsubscribe);
    }

    private static String title(Meeting m) {
        return m.getTitle() == null || m.getTitle().isBlank() ? "Reunião sem título" : m.getTitle();
    }

    private String dateLabel(Meeting m) {
        return DateTimeFormatter.ofPattern("EEE, dd/MM", PT_BR).withZone(zone).format(m.getCreatedAt().toInstant());
    }
}
