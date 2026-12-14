package app.ouvira.api.service;

import app.ouvira.api.repository.AdminAlertRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Alertas por e-mail para o admin ({@code ADMIN_EMAIL}). Deduplicação por chave numa janela
 * ({@code ouvira.alerts.dedup-window}, padrão 6 h): a mesma chave não manda dois e-mails na janela.
 * O controle fica no banco (tabela {@code admin_alert}), então reiniciar a API não zera a janela. Se o banco
 * falhar, cai num mapa em memória (uma instância só na VM).
 * Sem {@code ADMIN_EMAIL}, o alerta só vai para o log. Nunca lança exceção para quem chama.
 */
@Service
public class AdminAlertService {

    private static final Logger log = LoggerFactory.getLogger(AdminAlertService.class);

    private final EmailSender email;
    private final Clock clock;
    private final String to;
    private final Duration window;
    private final AdminAlertRepository repo;
    private final ConcurrentHashMap<String, Instant> lastSent = new ConcurrentHashMap<>();

    /** Só memória (testes e uso sem banco). */
    public AdminAlertService(EmailSender email, Clock clock, String to, Duration window) {
        this(email, clock, null, to, window);
    }

    @Autowired
    public AdminAlertService(EmailSender email, Clock clock, AdminAlertRepository repo,
                             @Value("${ouvira.admin.alert-email:}") String to,
                             @Value("${ouvira.alerts.dedup-window:PT6H}") Duration window) {
        this.email = email;
        this.repo = repo;
        this.clock = clock;
        this.to = to == null ? "" : to.trim();
        this.window = window;
    }

    /** Devolve true se o alerta saiu (ou foi para o log por falta de destinatário); false se foi suprimido. */
    public boolean alert(String key, String subject, String body) {
        Instant now = clock.instant();
        if (!due(key, now)) {
            log.debug("Alerta suprimido (já enviado na janela): {}", key);
            return false;
        }
        log.warn("ALERTA {}: {}", key, subject);
        if (to.isEmpty()) return true;
        try {
            email.sendAdminAlert(to, subject, body);
        } catch (RuntimeException e) {
            log.warn("Não foi possível enviar o alerta {}: {}", key, e.getMessage());
        }
        return true;
    }

    private boolean due(String key, Instant now) {
        if (repo != null) {
            try {
                return repo.markIfDue(key, now, window);
            } catch (RuntimeException e) {
                log.warn("Deduplicação de alertas no banco falhou, usando a memória: {}", e.getMessage());
            }
        }
        boolean[] fresh = {false};
        lastSent.compute(key, (k, last) -> {
            if (last != null && now.isBefore(last.plus(window))) return last;
            fresh[0] = true;
            return now;
        });
        return fresh[0];
    }
}
