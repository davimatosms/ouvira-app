package app.ouvira.api.service;

import java.util.Objects;

/**
 * Um e-mail pronto para envio. O texto é obrigatório (clientes sem HTML e antispam);
 * o HTML é opcional e, quando existe, vai como segunda parte de um multipart/alternative.
 */
public record EmailMessage(String to, String subject, String text, String html) {

    public EmailMessage {
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(text, "text");
    }

    public static EmailMessage textOnly(String to, String subject, String text) {
        return new EmailMessage(to, subject, text, null);
    }

    public boolean hasHtml() {
        return html != null && !html.isBlank();
    }
}
