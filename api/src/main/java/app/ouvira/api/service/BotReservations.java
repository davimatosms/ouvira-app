package app.ouvira.api.service;

import app.ouvira.api.model.BotSession;
import app.ouvira.api.model.BotStatus;
import app.ouvira.api.repository.BotSessionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.function.Predicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Minutos que o robô ainda vai gastar nas reuniões em que está agora: valem para o envio e para outro robô. */
@Service
public class BotReservations {

    /** Quanto reservar para uma reunião em andamento sem fim conhecido. */
    private static final int UNKNOWN_END_MINUTES = 60;

    private final BotSessionRepository sessions;
    private final ObjectMapper json;
    private final Clock clock;
    private final Duration stale;

    public BotReservations(BotSessionRepository sessions, ObjectMapper json, Clock clock,
                           @Value("${ouvira.bot.stale-minutes:5}") long staleMinutes) {
        this.sessions = sessions;
        this.json = json;
        this.clock = clock;
        this.stale = Duration.ofMinutes(staleMinutes);
    }

    /**
     * Soma a reserva das sessões ativas da pessoa que passam no filtro, fora {@code exceptId}. Sessão sem sinal de vida
     * há mais que o prazo de robô morto não reserva, mesmo antes de a limpeza marcá-la com erro.
     */
    public long seconds(long userId, Long exceptId, Predicate<BotSession> filter) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return sessions.findByOwnerIdAndStatusInAndHostSessionIdIsNull(userId, BotStatus.ACTIVE).stream()
                .filter(s -> exceptId == null || !exceptId.equals(s.getId()))
                .filter(s -> !s.getUpdatedAt().isBefore(now.minus(stale)))
                .filter(filter)
                .mapToLong(s -> reserved(s, now))
                .sum();
    }

    /**
     * A duração prevista da reunião em andamento, ou o tempo já gravado quando passou dela, nunca além do autorizado.
     * Sem a folga de 30 min: uma pequena sobra não perde nada, porque o áudio do robô não é recusado por cota.
     */
    private long reserved(BotSession s, OffsetDateTime now) {
        long granted = BotService.granted(s, json).map(BotService.Allowance::minutes).orElse(0) * 60L;
        long planned = s.getEndsAt() == null ? UNKNOWN_END_MINUTES * 60L
                : Duration.between(s.getStartsAt(), s.getEndsAt()).toSeconds();
        long elapsed = s.getJoinedAt() == null ? 0 : Duration.between(s.getJoinedAt(), now).toSeconds();
        return Math.min(granted, Math.max(planned, elapsed));
    }
}
