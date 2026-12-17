package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import jakarta.mail.BodyPart;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpEmailSenderTest {

    JavaMailSender mail = mock(JavaMailSender.class);
    EmailComposer composer = new EmailComposer("https://ouvira.app", "ajuda@ouvira.app", "America/Sao_Paulo", "");
    SmtpEmailSender sender = new SmtpEmailSender(mail, composer, "Ouvira <contato@ouvira.app>");

    SmtpEmailSenderTest() {
        when(mail.createMimeMessage()).thenAnswer(i -> new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void conviteVaiEmMultipartAlternativeComTextoEHtml() throws Exception {
        sender.sendInvite("ana@x.com", "ABCD-2345", "https://ouvira.app/entrar?convite=ABCD-2345",
                Instant.parse("2026-12-16T15:00:00Z"));

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mail).send(captor.capture());
        verify(mail, never()).send(any(SimpleMailMessage.class));
        MimeMessage m = captor.getValue();

        assertThat(m.getSubject()).isEqualTo("Seu convite para o beta da Ouvira chegou");
        assertThat(((InternetAddress) m.getFrom()[0]).getAddress()).isEqualTo("contato@ouvira.app");
        assertThat(((InternetAddress) m.getFrom()[0]).getPersonal()).isEqualTo("Ouvira");
        assertThat(m.getAllRecipients()).extracting(Object::toString).containsExactly("ana@x.com");
        assertThat(m.getContentType()).startsWith("multipart/alternative");

        MimeMultipart mp = (MimeMultipart) m.getContent();
        assertThat(mp.getCount()).isEqualTo(2);
        BodyPart text = mp.getBodyPart(0);
        BodyPart html = mp.getBodyPart(1);
        assertThat(text.getContentType()).startsWith("text/plain").containsIgnoringCase("utf-8");
        assertThat(html.getContentType()).startsWith("text/html").containsIgnoringCase("utf-8");
        assertThat((String) text.getContent()).contains("Seu código de convite: ABCD-2345").doesNotContain("<");
        assertThat((String) html.getContent()).contains(">ABCD-2345<").contains("16 de dezembro");
        assertThat((String) text.getContent()).contains("O Google não verificou este app").contains("Acessar ouvira.app");
        assertThat((String) html.getContent()).contains("O Google não verificou este app").contains("Acessar ouvira.app");

        // Nada de anexo inline: nenhuma parte com Content-ID ou multipart/related.
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        m.writeTo(raw);
        assertThat(raw.toString()).doesNotContainIgnoringCase("Content-ID").doesNotContain("multipart/related");
    }

    @Test
    void emailSemHtmlContinuaTextoSimples() {
        sender.sendMeetingReady("ana@x.com", "Daily", "https://ouvira.app/app/reuniao?id=1");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(captor.capture());
        verify(mail, never()).createMimeMessage();
        SimpleMailMessage m = captor.getValue();
        assertThat(m.getFrom()).isEqualTo("Ouvira <contato@ouvira.app>");
        assertThat(m.getTo()).containsExactly("ana@x.com");
        assertThat(m.getSubject()).isEqualTo("Sua reunião está pronta: Daily");
        assertThat(m.getText()).contains("https://ouvira.app/app/reuniao?id=1");
    }
}
