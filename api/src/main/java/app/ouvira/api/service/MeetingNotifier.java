package app.ouvira.api.service;

import app.ouvira.api.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Avisa por e-mail que a reunião ficou pronta. Falha no envio só vira log: nunca derruba o job. */
@Service
public class MeetingNotifier {

    private static final Logger log = LoggerFactory.getLogger(MeetingNotifier.class);

    private final AppUserRepository users;
    private final EmailSender email;
    private final String appUrl;

    public MeetingNotifier(AppUserRepository users, EmailSender email,
                           @Value("${ouvira.app-url:http://localhost:3000}") String appUrl) {
        this.users = users;
        this.email = email;
        this.appUrl = appUrl.endsWith("/") ? appUrl.substring(0, appUrl.length() - 1) : appUrl;
    }

    public void meetingReady(long ownerId, long meetingId, String title) {
        try {
            users.findById(ownerId).ifPresent(user -> {
                if (!user.isNotifyEmail()) return;
                String link = appUrl + "/app/reuniao?id=" + meetingId;
                email.sendMeetingReady(user.getEmail(), title == null || title.isBlank() ? "Reunião sem título" : title, link);
            });
        } catch (RuntimeException e) {
            log.warn("Não foi possível enviar o e-mail de reunião pronta ({}): {}", meetingId, e.getMessage());
        }
    }
}
