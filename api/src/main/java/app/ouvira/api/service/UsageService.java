package app.ouvira.api.service;

import app.ouvira.api.repository.UserUsageRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Uso por usuário: mês (zerado de forma preguiçosa quando o mês muda) e dia. */
@Service
public class UsageService {

    private final UserUsageRepository repo;
    private final Clock clock;
    private final ZoneId zone;

    public UsageService(UserUsageRepository repo, Clock clock,
                        @Value("${ouvira.timezone:America/Sao_Paulo}") String zone) {
        this.repo = repo;
        this.clock = clock;
        this.zone = ZoneId.of(zone);
    }

    LocalDate monthStart() {
        return LocalDate.now(clock.withZone(zone)).withDayOfMonth(1);
    }

    /** Zera o uso do mês se a coluna {@code usage_month} ainda aponta para um mês anterior. */
    public void resetIfNewMonth(long userId) {
        repo.resetIfNewMonth(userId, monthStart());
    }

    public long secondsUsedThisMonth(long userId) {
        resetIfNewMonth(userId);
        return repo.secondsUsed(userId);
    }

    /** Uso do mês mais os envios ainda na fila: é o que vale para aceitar mais áudio. */
    public long secondsCommittedThisMonth(long userId) {
        resetIfNewMonth(userId);
        return repo.secondsCommitted(userId);
    }

    /** Dentro de uma transação: um conferir-e-reservar por vez para a mesma pessoa. */
    public void lockQuota(long userId) {
        repo.lockQuota(userId);
    }

    public void addSeconds(long userId, int seconds) {
        resetIfNewMonth(userId);
        repo.addSeconds(userId, seconds);
    }

    /** Áudio enviado no dia local de {@code moment}: o teto diário que vale para uma reunião que começa nele. */
    public long secondsEnqueuedOn(long userId, java.time.OffsetDateTime moment) {
        LocalDate day = moment.atZoneSameInstant(zone).toLocalDate();
        return enqueuedSince(userId, day) - enqueuedSince(userId, day.plusDays(1));
    }

    public boolean sameDay(java.time.OffsetDateTime a, java.time.OffsetDateTime b) {
        return a.atZoneSameInstant(zone).toLocalDate().equals(b.atZoneSameInstant(zone).toLocalDate());
    }

    private long enqueuedSince(long userId, LocalDate day) {
        return repo.secondsEnqueuedSince(userId, java.time.OffsetDateTime.ofInstant(day.atStartOfDay(zone).toInstant(), zone));
    }

    /** Áudio enviado hoje (dia local) por este usuário, contando todos os jobs. */
    public long secondsEnqueuedToday(long userId) {
        var start = LocalDate.now(clock.withZone(zone)).atStartOfDay(zone).toInstant();
        return repo.secondsEnqueuedSince(userId, java.time.OffsetDateTime.ofInstant(start, zone));
    }
}
