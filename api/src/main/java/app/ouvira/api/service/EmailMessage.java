package app.ouvira.api.service;

import java.util.Objects;

/**
 * Um e-mail pronto para envio. O texto é obrigatório (clientes sem HTML e antispam);
 * o HTML é opcional e, quando existe, vai como segunda parte de um multipart/alternative.
 * {@code listUnsubscribe} é opcional: o link de descadastro com um clique, que vira os cabeçalhos
 * {@code List-Unsubscribe} e {@code List-Unsubscribe-Post} (RFC 8058).
 */
public record EmailMessage(String to, String subject, String text, String html, String listUnsubscribe) {

    public EmailMessage(String to, String subject, String text, String html) {
        this(to, subject, text, html, null);
    }

    public EmailMessage {
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(text, "text");
    }

    public static EmailMessage textOnly(String to, String subject, String text) {
        return new EmailMessage(to, subject, text, null);
    }

    public boolean hasListUnsubscribe() {
        return listUnsubscribe != null && !listUnsubscribe.isBlank();
    }

    public boolean hasHtml() {
        return html != null && !html.isBlank();
    }
}
