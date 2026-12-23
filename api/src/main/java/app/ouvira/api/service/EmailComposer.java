package app.ouvira.api.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Monta assunto, texto e (quando houver modelo) HTML de cada e-mail. Os senders só entregam.
 * Lista de espera, convite, código de login, recapitulação e resumo da semana têm HTML; para os outros ganharem HTML, basta criar o modelo em
 * {@code templates/email/} e preencher o campo {@code html} aqui.
 */
@Component
public class EmailComposer {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final String appUrl;
    private final String contact;
    private final ZoneId zone;
    private final String groupUrl;
    private final boolean inviteOnly;

    public EmailComposer(@Value("${ouvira.app-url:http://localhost:3000}") String appUrl,
                         @Value("${ouvira.mail.contact:ajuda@ouvira.app}") String contact,
                         @Value("${ouvira.timezone:America/Sao_Paulo}") String zone,
                         @Value("${ouvira.beta.group-url:}") String groupUrl,
                         @Value("${ouvira.beta.invite-only:false}") boolean inviteOnly) {
        this.appUrl = appUrl.replaceAll("/+$", "");
        this.contact = contact;
        this.zone = ZoneId.of(zone);
        this.inviteOnly = inviteOnly;
        this.groupUrl = groupUrl == null ? "" : groupUrl.trim();
    }

    /** Inscrição na lista de espera (vaga garantida; confirmar dá o link de indicação): modelos {@code lista-espera.html} e {@code lista-espera.txt}. */
    public EmailMessage waitlistConfirmation(String to, String confirmUrl) {
        Map<String, String> vars = Map.of("link", confirmUrl, "contato", contact, "assetsBase", appUrl);
        return new EmailMessage(to, "Sua vaga na lista de espera da Ouvira está garantida",
                EmailTemplate.text("lista-espera", vars), EmailTemplate.html("lista-espera", vars));
    }

    /** Código de login: modelos {@code codigo-login.html} e {@code codigo-login.txt}. */
    public EmailMessage loginCode(String to, String code) {
        Map<String, String> vars = Map.of("codigo", code, "contato", contact, "assetsBase", appUrl);
        return new EmailMessage(to, "Seu código de acesso à Ouvira: " + code,
                EmailTemplate.text("codigo-login", vars), EmailTemplate.html("codigo-login", vars));
    }

    public EmailMessage meetingReady(String to, String title, String link) {
        return EmailMessage.textOnly(to, "Sua reunião está pronta: " + title,
                "Olá!\n\nA transcrição e o resumo da reunião \"" + title + "\" ficaram prontos.\n\nAbra aqui:\n"
                        + link + "\n\nPara não receber mais estes avisos, desligue as notificações por e-mail no seu perfil."
                        + "\n\nEquipe Ouvira");
    }

    /** Chamada para o grupo do beta no WhatsApp, no convite (texto e HTML). */
    static final String GRUPO_CHAMADA = "Fale direto com o Davi, que está criando a Ouvira: no grupo do beta no WhatsApp "
            + "você tira dúvidas, conta o que achou e manda ideias.";

    /**
     * Botão "Entrar no grupo" no mesmo estilo do "Aceitar convite e entrar" (tabela, cor de ação), com o ícone do
     * WhatsApp em PNG branco servido pelo site ({@code /email-whatsapp.png}), porque muitos clientes de e-mail não
     * mostram SVG.
     */
    private String groupButtonHtml() {
        String href = EmailTemplate.escapeHtml(groupUrl);
        return "<p style=\"margin:0 0 14px 0;font-size:15px;line-height:1.55;color:#0E1A2B;\">"
                + EmailTemplate.escapeHtml(GRUPO_CHAMADA) + "</p>"
                + "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:0 0 28px 0;\"><tr>"
                + "<td style=\"border-radius:26px;background:#2459E8;\">"
                + "<a href=\"" + href + "\" style=\"display:inline-block;padding:13px 28px 13px 22px;font-size:16px;"
                + "font-weight:700;line-height:22px;color:#FFFFFF;text-decoration:none;border-radius:26px;\">"
                + "<img src=\"" + appUrl + "/email-whatsapp.png\" width=\"22\" height=\"22\" alt=\"\" "
                + "style=\"display:inline-block;vertical-align:middle;border:0;margin-right:10px;\">"
                + "<span style=\"vertical-align:middle;\">Entrar no grupo</span></a>"
                + "</td></tr></table>";
    }

    /** Convite do beta: modelos {@code convite-beta.html} e {@code convite-beta.txt}. */
    public EmailMessage invite(String to, String code, String link, Instant expiresAt) {
        boolean grupo = !groupUrl.isEmpty();
        Map<String, String> vars = Map.of(
                "nome", "",   // ainda não guardamos nome; com nome seria ", Ana"
                "codigo", code,
                "link", link,
                "validade", DateTimeFormatter.ofPattern("d 'de' MMMM", PT_BR).withZone(zone).format(expiresAt),
                "contato", contact,
                "assetsBase", appUrl,
                "grupoTxt", grupo ? GRUPO_CHAMADA + "\nEntrar no grupo: " + groupUrl + "\n\n" : "",
                "grupoHtml", grupo ? groupButtonHtml() : "");
        return new EmailMessage(to, "Seu convite para o beta da Ouvira chegou",
                EmailTemplate.text("convite-beta", vars), EmailTemplate.html("convite-beta", vars));
    }

    /**
     * Transcrição para quem participou de uma reunião agendada (#317): modelos {@code transcricao-participante.html}
     * e {@code .txt}. Leva o link de descadastro no rodapé e nos cabeçalhos List-Unsubscribe.
     */
    public EmailMessage participantTranscript(String to, String rawTitle, Instant meetingAt, String link, String unsubscribeUrl) {
        String title = subjectSafe(rawTitle);
        // beta fechado: ninguém cria conta sem convite, então o botão leva à lista de espera
        String utm = "?utm_source=transcricao&utm_medium=email&utm_campaign=participantes";
        Map<String, String> vars = Map.of(
                "titulo", title,
                // sem data: envio manual do dono (#503). A gravação pode ter sido importada dias depois da reunião
                "abertura", meetingAt == null
                        ? "Quem gravou esta reunião informou que você participou dela."
                        : "Você participou desta reunião em " + DateTimeFormatter.ofPattern("d 'de' MMMM", PT_BR).withZone(zone).format(meetingAt)
                                + ", e ela foi gravada com a Ouvira.",
                "motivo", meetingAt == null
                        ? "quem gravou a reunião informou o seu endereço"
                        : "participou desta reunião",
                "link", link,
                "site", appUrl + (inviteOnly ? "/" + utm + "#lista" : "/entrar/" + utm),
                "botao", inviteOnly ? "Entrar na lista de espera" : "Criar conta",
                "chamada", inviteOnly ? "Entre na lista de espera" : "Crie sua conta",
                "descadastrar", unsubscribeUrl,
                "contato", contact,
                "assetsBase", appUrl);
        return new EmailMessage(to, "Transcrição pronta: " + title,
                EmailTemplate.text("transcricao-participante", vars), EmailTemplate.html("transcricao-participante", vars),
                unsubscribeUrl);
    }

    /** Recapitulação após a reunião: modelos {@code recapitulacao.html} e {@code recapitulacao.txt}. */
    /** O título é escrito por quem gravou e vai a terceiros: uma linha só, sem controle, no máximo 120 caracteres. */
    private static String subjectSafe(String title) {
        String one = title.replaceAll("[\\s\\p{Cc}\\p{Zl}\\p{Zp}\\u202A-\\u202E\\u2066-\\u2069]+", " ").strip();
        // sem isto, "site.com" no título vira link no e-mail de um terceiro; U+2024 tem cara de ponto e não linka
        one = one.replace("://", ": ").replaceAll("(?<=[\\p{L}\\p{N}-])[.\u3002\uFF0E\uFF61](?=\\p{L}{2})", "\u2024");
        if (one.codePointCount(0, one.length()) <= 120) return one;
        return one.substring(0, one.offsetByCodePoints(0, 119)).strip() + "…";
    }

    public EmailMessage meetingRecap(String to, MeetingRecap r) {
        String prefs = appUrl + "/app/conta";
        String title = r.title();
        String intro = "A reunião \"" + title + "\" ficou pronta. Aqui vai o essencial; a transcrição completa está no app.";
        List<String> taskLines = r.tasks().stream().map(EmailComposer::taskLine).toList();

        Map<String, String> text = Map.of(
                "intro", intro,
                "resumo", EmailMarkdown.toText(r.summaryMd()),
                "decisoes", bullets(r.decisions(), "Nenhuma decisão registrada."),
                "tarefas", bullets(taskLines, "Nenhuma tarefa registrada."),
                "perguntas", r.openQuestions() == null || r.openQuestions().isEmpty() ? ""
                        : "PERGUNTAS EM ABERTO\n" + bullets(r.openQuestions(), "") + "\n\n",
                "link", r.link(), "preferencias", prefs);

        Map<String, String> html = new HashMap<>();
        html.put("titulo", title);
        html.put("etiqueta", "Reunião pronta");
        html.put("preview", "Resumo, decisões e tarefas de " + title);
        html.put("intro", intro);
        html.put("link", r.link());
        html.put("botao", "Abrir a reunião");
        html.put("preferencias", prefs);
        html.put("assetsBase", appUrl);
        html.put("resumo", EmailMarkdown.toHtml(r.summaryMd()));
        html.put("decisoes", htmlList(r.decisions(), "Nenhuma decisão registrada."));
        html.put("tarefas", htmlList(taskLines, "Nenhuma tarefa registrada."));
        html.put("perguntas", r.openQuestions() == null || r.openQuestions().isEmpty() ? ""
                : "<h2 style=\"margin:20px 0 8px 0;font-size:16px;color:#0E1A2B;\">Perguntas em aberto</h2>"
                        + htmlList(r.openQuestions(), ""));

        return new EmailMessage(to, "Recapitulação: " + title,
                EmailTemplate.text("recapitulacao", text), EmailTemplate.html("recapitulacao", html));
    }

    /** Resumo da semana: modelos {@code resumo-semana.html} e {@code resumo-semana.txt}. */
    public EmailMessage weeklyDigest(String to, WeeklyDigest d) {
        int n = d.meetings().size();
        String intro = (n == 1 ? "Você teve 1 reunião " : "Você teve " + n + " reuniões ") + d.weekLabel() + ".";

        List<String> meetingLines = d.meetings().stream()
                .map(m -> m.dateLabel() + " - " + m.title() + " (" + m.link() + ")").toList();
        List<String> decisionLines = d.decisions().stream()
                .map(x -> x.text() + " (" + x.meetingTitle() + ")").toList();
        List<String> taskLines = d.openTasks().stream()
                .map(t -> taskLine(new MeetingRecap.Task(t.text(), t.owner(), t.due())) + " (" + t.meetingTitle() + ")")
                .toList();

        Map<String, String> text = Map.of("intro", intro,
                "reunioes", bullets(meetingLines, ""),
                "decisoes", bullets(decisionLines, "Nenhuma decisão registrada."),
                "tarefas", bullets(taskLines, "Nenhuma tarefa em aberto."),
                "link", d.appUrl(), "descadastrar", d.unsubscribeUrl());

        StringBuilder meetingsHtml = new StringBuilder("<ul style=\"margin:0 0 12px 0;padding-left:20px;\">");
        for (WeeklyDigest.Meeting m : d.meetings()) {
            meetingsHtml.append(LI).append(EmailTemplate.escapeHtml(m.dateLabel())).append(" - <a href=\"")
                    .append(EmailTemplate.escapeHtml(m.link())).append("\" style=\"color:#1D4ED0;\">")
                    .append(EmailTemplate.escapeHtml(m.title())).append("</a></li>");
        }
        meetingsHtml.append("</ul>");

        Map<String, String> html = new HashMap<>();
        html.put("titulo", "Sua semana na Ouvira");
        html.put("etiqueta", "Resumo da semana");
        html.put("preview", intro);
        html.put("intro", intro);
        html.put("link", d.appUrl());
        html.put("botao", "Abrir a Ouvira");
        html.put("descadastrar", d.unsubscribeUrl());
        html.put("assetsBase", appUrl);
        html.put("reunioes", meetingsHtml.toString());
        html.put("decisoes", htmlList(decisionLines, "Nenhuma decisão registrada."));
        html.put("tarefas", htmlList(taskLines, "Nenhuma tarefa em aberto."));

        return new EmailMessage(to, "Sua semana na Ouvira: " + n + (n == 1 ? " reunião" : " reuniões"),
                EmailTemplate.text("resumo-semana", text), EmailTemplate.html("resumo-semana", html));
    }

    private static final String LI = "<li style=\"margin:0 0 4px 0;font-size:15px;line-height:1.5;color:#0E1A2B;\">";

    static String taskLine(MeetingRecap.Task t) {
        StringBuilder sb = new StringBuilder(t.text());
        if (t.owner() != null && !t.owner().isBlank()) sb.append(" - ").append(t.owner());
        if (t.due() != null && !t.due().isBlank()) sb.append(" (até ").append(dueDate(t.due())).append(")");
        return sb.toString();
    }

    /** Data ISO vira dd/mm/aaaa; prazo escrito de outro jeito ("sexta") passa como está. */
    private static String dueDate(String due) {
        try {
            return java.time.LocalDate.parse(due).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (java.time.format.DateTimeParseException e) {
            return due;
        }
    }

    private static String bullets(List<String> items, String empty) {
        if (items == null || items.isEmpty()) return empty;
        return String.join("\n", items.stream().map(i -> "- " + i).toList());
    }

    private static String htmlList(List<String> items, String empty) {
        if (items == null || items.isEmpty()) {
            return "<p style=\"margin:0 0 10px 0;font-size:15px;color:#4A5A70;\">" + EmailTemplate.escapeHtml(empty) + "</p>";
        }
        StringBuilder sb = new StringBuilder("<ul style=\"margin:0 0 12px 0;padding-left:20px;\">");
        for (String i : items) sb.append(LI).append(EmailTemplate.escapeHtml(i)).append("</li>");
        return sb.append("</ul>").toString();
    }

    public EmailMessage adminAlert(String to, String subject, String body) {
        return EmailMessage.textOnly(to, "[Ouvira] " + subject, body);
    }
}
