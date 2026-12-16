package app.ouvira.api.service;

import app.ouvira.api.model.Summary;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Avisa por e-mail que a reunião ficou pronta: a recapitulação completa se {@code recapEmail} estiver ligado;
 * senão o aviso simples, se {@code notifyEmail} estiver ligado. Nunca os dois. Falha no envio só vira log: nunca derruba o job. */
@Service
public class MeetingNotifier {

    private static final Logger log = LoggerFactory.getLogger(MeetingNotifier.class);

    private final AppUserRepository users;
    private final SummaryRepository summaries;
    private final TaskRepository tasks;
    private final EmailSender email;
    private final String appUrl;

    public MeetingNotifier(AppUserRepository users, SummaryRepository summaries, TaskRepository tasks, EmailSender email,
                           @Value("${ouvira.app-url:http://localhost:3000}") String appUrl) {
        this.users = users;
        this.summaries = summaries;
        this.tasks = tasks;
        this.email = email;
        this.appUrl = appUrl.endsWith("/") ? appUrl.substring(0, appUrl.length() - 1) : appUrl;
    }

    /** O link do e-mail leva o id público da reunião: a rota do app só aceita UUID (#161). */
    public void meetingReady(long ownerId, long meetingId, java.util.UUID publicId, String title) {
        try {
            users.findById(ownerId).ifPresent(user -> {
                String shownTitle = title == null || title.isBlank() ? "Reunião sem título" : title;
                String link = appUrl + "/app/reuniao?id=" + publicId;
                if (user.isRecapEmail()) {
                    email.sendMeetingRecap(user.getEmail(), recap(meetingId, shownTitle, link));
                } else if (user.isNotifyEmail()) {
                    email.sendMeetingReady(user.getEmail(), shownTitle, link);
                }
            });
        } catch (RuntimeException e) {
            log.warn("Não foi possível enviar o e-mail de reunião pronta ({}): {}", meetingId, e.getMessage());
        }
    }

    MeetingRecap recap(long meetingId, String title, String link) {
        Summary summary = summaries.findById(meetingId).orElse(null);
        List<MeetingRecap.Task> taskList = tasks.findByMeetingIdOrderByIdAsc(meetingId).stream()
                .map(t -> new MeetingRecap.Task(t.getDescription(), t.getAssignee(),
                        t.getDueDate() == null ? null : t.getDueDate().toString()))
                .toList();
        return new MeetingRecap(title, link, summary == null ? "" : summary.getSummaryMd(),
                summary == null ? List.of() : List.copyOf(summary.getDecisions()), taskList,
                summary == null ? List.of() : List.copyOf(summary.getOpenQuestions()));
    }
}
