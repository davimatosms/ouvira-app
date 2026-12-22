package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.*;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EmailTemplateTest {

    EmailComposer composer = new EmailComposer("https://ouvira.app/", "ajuda@ouvira.app", "America/Sao_Paulo", "", true);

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
                .contains("mailto:ajuda@ouvira.app")
                .contains("src=\"https://ouvira.app/icon-192.png\"");
    }

    @Test
    void conviteSemGrupoNaoMencionaWhatsApp() {
        EmailMessage m = composer.invite("ana@x.com", "ABCD-2345", "https://ouvira.app/entrar?convite=ABCD-2345", expires);

        assertThat(m.text()).doesNotContain("WhatsApp").doesNotContain("{{");
        assertThat(m.html()).doesNotContain("WhatsApp").doesNotContain("{{");
    }

    @Test
    void conviteComGrupoMostraOLinkNoTextoENoHtml() {
        EmailComposer comGrupo = new EmailComposer("https://ouvira.app/", "ajuda@ouvira.app", "America/Sao_Paulo",
                " https://chat.whatsapp.com/abc?x=1&y=2 ", true);
        EmailMessage m = comGrupo.invite("ana@x.com", "ABCD-2345", "https://ouvira.app/entrar?convite=ABCD-2345", expires);

        assertThat(m.text())
                .contains("Fale direto com o Davi")
                .contains("Entrar no grupo: https://chat.whatsapp.com/abc?x=1&y=2")
                .doesNotContain("{{");
        assertThat(m.html())
                .contains("Fale direto com o Davi")
                .contains("href=\"https://chat.whatsapp.com/abc?x=1&amp;y=2\"")
                .contains(">Entrar no grupo</span></a>")
                .contains("src=\"https://ouvira.app/email-whatsapp.png\"")
                .contains("background:#2459E8")
                .doesNotContain("{{");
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
                .contains("Contato: ajuda@ouvira.app");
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
    void codigoDeLoginTemHtmlComOCodigoETextoPuro() {
        EmailMessage m = composer.loginCode("a@x.com", "123456");
        assertThat(m.subject()).isEqualTo("Seu código de acesso à Ouvira: 123456");
        assertThat(m.hasHtml()).isTrue();
        assertThat(m.html()).contains(">123456<").doesNotContain("{{");
        assertThat(m.text()).contains("    123456").doesNotContain("{{");
    }

    @Test
    void listaDeEsperaTemHtmlComBotaoELinkETextoPuro() {
        String link = "https://ouvira.app/lista-de-espera/confirmar/?token=abc&x=1";
        EmailMessage m = composer.waitlistConfirmation("a@x.com", link);
        assertThat(m.subject()).isEqualTo("Sua vaga na lista de espera da Ouvira está garantida");
        assertThat(m.hasHtml()).isTrue();
        assertThat(m.html()).contains("href=\"https://ouvira.app/lista-de-espera/confirmar/?token=abc&amp;x=1\"")
                .contains("Confirmar e ganhar meu link").doesNotContain("{{").doesNotContain("<!--");
        assertThat(m.text()).contains(link).doesNotContain("{{");
    }

    @Test
    void outrosEmailsContinuamSoTexto() {
        assertThat(composer.meetingReady("a@x.com", "Daily", "https://ouvira.app/app/reuniao?id=1").hasHtml()).isFalse();
        assertThat(composer.adminAlert("a@x.com", "s", "b").hasHtml()).isFalse();
    }

    @Test
    void logDoSenderSemSmtpNaoDespejaOHtml() {
        EmailMessage m = composer.invite("ana@x.com", "ABCD-2345", "https://ouvira.app/entrar?convite=ABCD-2345", expires);
        String note = LoggingEmailSender.htmlNote(m);
        assertThat(note).startsWith(" [+ HTML, ").endsWith(" caracteres]").doesNotContain("<");
        assertThat(LoggingEmailSender.htmlNote(EmailMessage.textOnly("a@x.com", "s", "t"))).isEmpty();
    }

    @Test
    void botaoDaTranscricaoSegueOBeta() {
        EmailMessage fechado = composer.participantTranscript("a@x.com", "Kickoff", expires, "https://l", "https://u");
        assertThat(fechado.html()).contains("Entrar na lista de espera").doesNotContain("Criar conta").doesNotContain("{{")
                .contains("https://ouvira.app/?utm_source=transcricao&amp;utm_medium=email&amp;utm_campaign=participantes#lista");
        assertThat(fechado.text()).contains("Entre na lista de espera:").doesNotContain("{{");

        EmailMessage aberto = new EmailComposer("https://ouvira.app/", "ajuda@ouvira.app", "America/Sao_Paulo", "", false)
                .participantTranscript("a@x.com", "Kickoff", expires, "https://l", "https://u");
        assertThat(aberto.html()).contains("Criar conta").doesNotContain("lista de espera").doesNotContain("{{")
                .contains("https://ouvira.app/entrar/?utm_source=transcricao&amp;utm_medium=email&amp;utm_campaign=participantes");
        assertThat(aberto.text()).contains("Crie sua conta:")
                .contains("https://ouvira.app/entrar/?utm_source=transcricao&utm_medium=email&utm_campaign=participantes");
    }

    @Test
    void envioManualNaoInventaADataDaReuniao() {
        EmailMessage m = composer.participantTranscript("a@x.com", "Kickoff", null, "https://l", "https://u");
        assertThat(m.text()).contains("Quem gravou esta reunião informou que você participou dela.").doesNotContain("reunião em ").doesNotContain("{{");
        assertThat(m.html()).contains("Quem gravou esta reunião informou").doesNotContain("{{");
    }

    @Test
    void tituloDaTranscricaoVaiEmUmaLinhaCurtaEEscapado() {
        EmailMessage m = composer.participantTranscript("a@x.com", "Oi\r\nBcc: x@y.com\u0007 <b>" + "a".repeat(300), null, "https://l", "https://u");
        assertThat(m.subject()).startsWith("Transcrição pronta: Oi Bcc: x@y\u2024com <b>").doesNotContain("\r", "\n", "\u0007").endsWith("…");
        assertThat(m.subject().length()).isLessThanOrEqualTo("Transcrição pronta: ".length() + 120);
        assertThat(m.html()).contains("&lt;b&gt;").doesNotContain("<b>a");
    }

    @Test
    void urlNoTituloNaoViraLinkETituloComumNaoMuda() {
        assertThat(composer.participantTranscript("a@x.com", "Veja https://golpe.example.com agora", null, "https://l", "https://u").subject())
                .doesNotContain("://", "golpe.", "example.com");
        assertThat(composer.participantTranscript("a@x.com", "Sprint 2.0: revisão. Ata 10.12", null, "https://l", "https://u").subject())
                .isEqualTo("Transcrição pronta: Sprint 2.0: revisão. Ata 10.12");
    }

    @Test
    void rodapeNaoAfirmaPresencaNoEnvioManual() {
        EmailMessage manual = composer.participantTranscript("a@x.com", "K", null, "https://l", "https://u");
        assertThat(manual.text()).contains("porque quem gravou a reunião informou o seu endereço.").doesNotContain("porque participou");
        assertThat(manual.html()).contains("porque quem gravou a reunião informou o seu endereço.");
        assertThat(composer.participantTranscript("a@x.com", "K", expires, "https://l", "https://u").text())
                .contains("porque participou desta reunião.");
    }
}
