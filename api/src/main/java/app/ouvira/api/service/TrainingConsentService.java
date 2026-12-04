package app.ouvira.api.service;

import app.ouvira.api.dto.TrainingConsentResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.UnauthorizedException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.TrainingConsentEvent;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.TrainingConsentEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aceite opcional (desligado por padrão) para usar o áudio e as transcrições no treino de IA.
 * Cada aceite e revogação entra no histórico, com a versão do texto, para servir de prova (LGPD).
 */
@Service
public class TrainingConsentService {

    private final AppUserRepository users;
    private final TrainingConsentEventRepository events;
    private final MeetingRepository meetings;
    private final Clock clock;
    private final String currentVersion;

    public TrainingConsentService(AppUserRepository users, TrainingConsentEventRepository events,
                                  MeetingRepository meetings, Clock clock,
                                  @Value("${ouvira.training.consent-version:2026-12-04}") String currentVersion) {
        this.users = users;
        this.events = events;
        this.meetings = meetings;
        this.clock = clock;
        this.currentVersion = currentVersion;
    }

    @Transactional(readOnly = true)
    public TrainingConsentResponse get(long userId) {
        return toResponse(find(userId));
    }

    @Transactional
    public TrainingConsentResponse set(long userId, boolean accepted, String version) {
        AppUser user = find(userId);
        Instant now = clock.instant();
        if (accepted) {
            if (version == null || !version.equals(currentVersion)) {
                throw new BadRequestException("O texto do aceite mudou. Leia a versão atual e confirme de novo.");
            }
            // Idempotente: aceitar de novo a mesma versão não cria evento nem muda a data da prova.
            if (!user.hasTrainingConsent() || !version.equals(user.getTrainingConsentVersion())) {
                user.acceptTraining(now, version);
                events.save(new TrainingConsentEvent(userId, TrainingConsentEvent.ACCEPTED, version, now));
            }
        } else if (user.hasTrainingConsent()) {
            String acceptedVersion = user.getTrainingConsentVersion();
            user.revokeTraining();
            events.save(new TrainingConsentEvent(userId, TrainingConsentEvent.REVOKED, acceptedVersion, now));
            excludeFromTraining(userId, now);
        }
        return toResponse(user);
    }

    /**
     * Revogar tira os dados da pessoa do conjunto de treino: aqui só marcamos as reuniões.
     * TODO(treino): quando existir pipeline de treino, ele deve ignorar reuniões com {@code training_excluded_at}
     * (e quem não tem aceite ativo) e remover o que já foi exportado para conjuntos anteriores.
     */
    private void excludeFromTraining(long userId, Instant now) {
        OffsetDateTime at = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
        for (Meeting meeting : meetings.findByOwnerId(userId)) {
            if (meeting.getTrainingExcludedAt() == null) meeting.setTrainingExcludedAt(at);
        }
    }

    private TrainingConsentResponse toResponse(AppUser user) {
        return new TrainingConsentResponse(user.hasTrainingConsent(), user.getTrainingConsentAt(),
                user.getTrainingConsentVersion(), currentVersion);
    }

    private AppUser find(long userId) {
        return users.findById(userId).orElseThrow(() -> new UnauthorizedException("Sessão inválida. Entre de novo."));
    }
}
