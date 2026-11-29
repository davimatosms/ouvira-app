package app.ouvira.api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** TODO: trocar por implementação com Oracle Email Delivery (free tier). */
@Component
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public void sendWaitlistConfirmation(String to, String confirmUrl) {
        log.info("[e-mail simulado] confirmação da lista de espera para {}: {}", to, confirmUrl);
    }
}
