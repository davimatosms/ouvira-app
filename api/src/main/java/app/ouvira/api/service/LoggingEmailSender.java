package app.ouvira.api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/** Usado quando não há SMTP configurado (dev): mostra o conteúdo no log. */
@Component
@ConditionalOnExpression("'${spring.mail.host:}'.isEmpty()")
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    private final EmailComposer composer;

    public LoggingEmailSender(EmailComposer composer) {
        this.composer = composer;
    }

    @Override
    public void sendWaitlistConfirmation(String to, String confirmUrl) {
        log.info("[e-mail simulado] confirmação da lista de espera para {}: {}", to, confirmUrl);
    }

    @Override
    public void sendLoginCode(String to, String code) {
        log.info("[e-mail simulado] código de login para {}: {}", to, code);
    }

    @Override
    public void sendMeetingReady(String to, String title, String link) {
        log.info("[e-mail simulado] reunião pronta para {}: {} ({})", to, title, link);
    }

    @Override
    public void sendMeetingRecap(String to, MeetingRecap recap) {
        EmailMessage msg = composer.meetingRecap(to, recap);   // monta de verdade para validar o modelo em dev
        log.info("[e-mail simulado] recapitulação para {}: {} ({}){}", to, recap.title(), recap.link(), htmlNote(msg));
    }

    @Override
    public void sendWeeklyDigest(String to, WeeklyDigest digest) {
        EmailMessage msg = composer.weeklyDigest(to, digest);
        log.info("[e-mail simulado] resumo da semana para {}: {} reunião(ões), descadastro {}{}",
                to, digest.meetings().size(), digest.unsubscribeUrl(), htmlNote(msg));
    }

    @Override
    public void sendInvite(String to, String code, String link, java.time.Instant expiresAt) {
        // Monta o e-mail de verdade (valida o modelo em dev), mas só registra que houve HTML.
        EmailMessage msg = composer.invite(to, code, link, expiresAt);
        log.info("[e-mail simulado] convite do beta para {}: código {} ({}), vale até {}{}",
                to, code, link, expiresAt, htmlNote(msg));
    }

    @Override
    public void sendParticipantTranscript(String to, String title, java.time.Instant meetingAt, String link, String unsubscribeUrl) {
        EmailMessage msg = composer.participantTranscript(to, title, meetingAt, link, unsubscribeUrl);
        log.info("[e-mail simulado] transcrição para participante {}: {} ({}), descadastro {}{}",
                to, title, link, unsubscribeUrl, htmlNote(msg));
    }

    @Override
    public void sendAdminAlert(String to, String subject, String body) {
        log.warn("[e-mail simulado] alerta para {}: {} | {}", to, subject, body);
    }

    /** Resumo da parte HTML para o log, sem despejar o conteúdo. */
    static String htmlNote(EmailMessage msg) {
        return msg.hasHtml() ? " [+ HTML, " + msg.html().length() + " caracteres]" : "";
    }
}
