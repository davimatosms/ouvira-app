package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.*;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EmailTemplateTest {

    EmailComposer composer = new EmailComposer("https://ouvira.app/", "contato@ouvira.app", "America/Sao_Paulo");

    // 16/12 às 02:00 UTC ainda é 15/12 em São Paulo.
    Instant expires = Instant.parse("2026-12-16T02:00:00Z");

    @Test
    void conviteHtmlPreencheTodasAsVariaveis() {
        EmailMessage m = composer.invite("ana@x.com", "ABCD-2345", "https://ouvira.app/entrar?convite=ABCD-2345", expires);

        assertThat(m.hasHtml()).isTrue();
        assertThat(m.html())
                .doesNotContain("{{")
                .doesNotContain("<!--")
                .contains("Sua vez chegou.")
                .contains(">ABCD-2345<")
                .contains("href=\"https://ouvira.app/entrar?convite=ABCD-2345\"")
                .contains("vale até 15 de dezembro")
                .contains("mailto:contato@ouvira.app")
                .contains("src=\"https://ouvira.app/icon-192.png\"");
    }

    @Test
    void conviteTextoUsaOModeloTxtSemEscape() {
        EmailMessage m = composer.invite("ana@x.com", "ABCD-2345", "https://ouvira.app/entrar?convite=A&b=1", expires);

        assertThat(m.subject()).isEqualTo("Seu convite para o beta da Ouvira chegou");
        assertThat(m.text())
                .doesNotContain("{{")
                .contains("Seu código de convite: ABCD-2345")
                .contains("https://ouvira.app/entrar?convite=A&b=1")
                .contains("O convite vale até 15 de dezembro")
                .contains("Contato: contato@ouvira.app");
        assertThat(m.html()).contains("href=\"https://ouvira.app/entrar?convite=A&amp;b=1\"");
    }

    @Test
    void escapaValoresNoHtml() {
        EmailMessage m = composer.invite("ana@x.com", "<script>alert('x')</script>",
                "https://ouvira.app/entrar?convite=\"><img src=x>", expires);

        assertThat(m.html())
                .doesNotContain("<script>")
                .doesNotContain("\"><img src=x>")
                .contains("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;")
                .contains("convite=&quot;&gt;&lt;img src=x&gt;");
    }

    @Test
    void placeholderSemValorEhErro() {
        assertThatThrownBy(() -> EmailTemplate.fill("x.html", "Oi {{nome}} {{falta}}", Map.of("nome", "Ana"), true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("falta");
    }

    @Test
    void valorComCifraoOuBarraNaoQuebraATroca() {
        assertThat(EmailTemplate.fill("x.txt", "[{{v}}]", Map.of("v", "R$ 1\\2"), false)).isEqualTo("[R$ 1\\2]");
    }

    @Test
    void outrosEmailsContinuamSoTexto() {
        assertThat(composer.loginCode("a@x.com", "123456").hasHtml()).isFalse();
        assertThat(composer.meetingReady("a@x.com", "Daily", "https://ouvira.app/app/reuniao?id=1").hasHtml()).isFalse();
        assertThat(composer.waitlistConfirmation("a@x.com", "https://api/c").hasHtml()).isFalse();
        assertThat(composer.adminAlert("a@x.com", "s", "b").hasHtml()).isFalse();
    }

    @Test
    void logDoSenderSemSmtpNaoDespejaOHtml() {
        EmailMessage m = composer.invite("ana@x.com", "ABCD-2345", "https://ouvira.app/entrar?convite=ABCD-2345", expires);
        String note = LoggingEmailSender.htmlNote(m);
        assertThat(note).startsWith(" [+ HTML, ").endsWith(" caracteres]").doesNotContain("<");
        assertThat(LoggingEmailSender.htmlNote(EmailMessage.textOnly("a@x.com", "s", "t"))).isEmpty();
    }
}
