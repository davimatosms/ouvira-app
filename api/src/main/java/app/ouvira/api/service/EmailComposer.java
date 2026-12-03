package app.ouvira.api.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Monta assunto, texto e (quando houver modelo) HTML de cada e-mail. Os senders só entregam.
 * Hoje só o convite do beta tem HTML; para os outros ganharem HTML, basta criar o modelo em
 * {@code templates/email/} e preencher o campo {@code html} aqui.
 */
@Component
public class EmailComposer {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final String appUrl;
    private final String contact;
    private final ZoneId zone;

    public EmailComposer(@Value("${ouvira.app-url:http://localhost:3000}") String appUrl,
                         @Value("${ouvira.mail.contact:contato@ouvira.app}") String contact,
                         @Value("${ouvira.timezone:America/Sao_Paulo}") String zone) {
        this.appUrl = appUrl.replaceAll("/+$", "");
        this.contact = contact;
        this.zone = ZoneId.of(zone);
    }

    public EmailMessage waitlistConfirmation(String to, String confirmUrl) {
        return EmailMessage.textOnly(to, "Confirme seu e-mail na lista de espera da Ouvira",
                "Olá!\n\nPara confirmar sua vaga na lista de espera da Ouvira, abra o link:\n"
                        + confirmUrl + "\n\nSe você não pediu isso, é só ignorar este e-mail.\n\nEquipe Ouvira");
    }

    public EmailMessage loginCode(String to, String code) {
        return EmailMessage.textOnly(to, "Seu código de acesso à Ouvira: " + code,
                "Seu código para entrar na Ouvira é:\n\n    " + code
                        + "\n\nEle vale por 10 minutos e só pode ser usado uma vez."
                        + "\nSe você não tentou entrar, ignore este e-mail.\n\nEquipe Ouvira");
    }

    public EmailMessage meetingReady(String to, String title, String link) {
        return EmailMessage.textOnly(to, "Sua reunião está pronta: " + title,
                "Olá!\n\nA transcrição e o resumo da reunião \"" + title + "\" ficaram prontos.\n\nAbra aqui:\n"
                        + link + "\n\nPara não receber mais estes avisos, desligue as notificações por e-mail no seu perfil."
                        + "\n\nEquipe Ouvira");
    }

    /** Convite do beta: modelos {@code convite-beta.html} e {@code convite-beta.txt}. */
    public EmailMessage invite(String to, String code, String link, Instant expiresAt) {
        Map<String, String> vars = Map.of(
                "nome", "",   // ainda não guardamos nome; com nome seria ", Ana"
                "codigo", code,
                "link", link,
                "validade", DateTimeFormatter.ofPattern("d 'de' MMMM", PT_BR).withZone(zone).format(expiresAt),
                "contato", contact,
                "assetsBase", appUrl);
        return new EmailMessage(to, "Seu convite para o beta da Ouvira chegou",
                EmailTemplate.text("convite-beta", vars), EmailTemplate.html("convite-beta", vars));
    }

    public EmailMessage adminAlert(String to, String subject, String body) {
        return EmailMessage.textOnly(to, "[Ouvira] " + subject, body);
    }
}
