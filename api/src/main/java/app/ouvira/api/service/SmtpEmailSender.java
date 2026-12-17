package app.ouvira.api.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Envio real por SMTP (Oracle Email Delivery). Ativo só com {@code spring.mail.host}. */
@Component
@ConditionalOnExpression("!'${spring.mail.host:}'.isEmpty()")
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final EmailComposer composer;
    private final String from;

    public SmtpEmailSender(JavaMailSender mailSender, EmailComposer composer,
                           @Value("${ouvira.mail.from:Ouvira <contato@ouvira.app>}") String from) {
        this.mailSender = mailSender;
        this.composer = composer;
        this.from = from;
    }

    @Override
    public void sendWaitlistConfirmation(String to, String confirmUrl) {
        send(composer.waitlistConfirmation(to, confirmUrl));
    }

    @Override
    public void sendLoginCode(String to, String code) {
        send(composer.loginCode(to, code));
    }

    @Override
    public void sendMeetingReady(String to, String title, String link) {
        send(composer.meetingReady(to, title, link));
    }

    @Override
    public void sendMeetingRecap(String to, MeetingRecap recap) {
        send(composer.meetingRecap(to, recap));
    }

    @Override
    public void sendWeeklyDigest(String to, WeeklyDigest digest) {
        send(composer.weeklyDigest(to, digest));
    }

    @Override
    public void sendInvite(String to, String code, String link, Instant expiresAt) {
        send(composer.invite(to, code, link, expiresAt));
    }

    @Override
    public void sendParticipantTranscript(String to, String title, Instant meetingAt, String link, String unsubscribeUrl) {
        send(composer.participantTranscript(to, title, meetingAt, link, unsubscribeUrl));
    }

    @Override
    public void sendAdminAlert(String to, String subject, String body) {
        send(composer.adminAlert(to, subject, body));
    }

    /** Só texto: mensagem simples. Com HTML: multipart/alternative (texto primeiro, HTML por último). */
    void send(EmailMessage msg) {
        if (!msg.hasHtml() && !msg.hasListUnsubscribe()) {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(from);
            m.setTo(msg.to());
            m.setSubject(msg.subject());
            m.setText(msg.text());
            mailSender.send(m);
            return;
        }
        mailSender.send(toMime(msg));
    }

    MimeMessage toMime(EmailMessage msg) {
        String utf8 = StandardCharsets.UTF_8.name();
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            mime.setFrom(new InternetAddress(from, true));
            mime.setRecipients(MimeMessage.RecipientType.TO, InternetAddress.parse(msg.to(), true));
            mime.setSubject(msg.subject(), utf8);
            if (msg.hasListUnsubscribe()) {
                mime.setHeader("List-Unsubscribe", "<" + msg.listUnsubscribe() + ">");
                mime.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
            }
            if (!msg.hasHtml()) {
                mime.setText(msg.text(), utf8, "plain");
                mime.saveChanges();
                return mime;
            }

            MimeBodyPart text = new MimeBodyPart();
            text.setText(msg.text(), utf8, "plain");
            MimeBodyPart html = new MimeBodyPart();
            html.setText(msg.html(), utf8, "html");

            MimeMultipart alternative = new MimeMultipart("alternative");
            alternative.addBodyPart(text);
            alternative.addBodyPart(html);
            mime.setContent(alternative);
            mime.saveChanges();
            return mime;
        } catch (MessagingException e) {
            throw new MailPreparationException("Não deu para montar o e-mail para " + msg.to(), e);
        }
    }
}
