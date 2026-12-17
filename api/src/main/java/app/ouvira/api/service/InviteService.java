package app.ouvira.api.service;

import app.ouvira.api.dto.InviteResponse;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Invite;
import app.ouvira.api.model.WaitlistEntry;
import app.ouvira.api.repository.InviteRepository;
import app.ouvira.api.repository.WaitlistRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Convites do beta a partir da lista de espera (rotas de admin). O e-mail sai depois do commit:
 * se o envio falhar, o convite fica com {@code sentAt} nulo e o admin pode reenviar.
 */
@Service
public class InviteService {

    private static final Logger log = LoggerFactory.getLogger(InviteService.class);

    private record Issued(Invite invite, String code) {}

    private final InviteRepository invites;
    private final WaitlistRepository waitlist;
    private final EmailSender email;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final Duration validity;
    private final String appUrl;

    public InviteService(InviteRepository invites, WaitlistRepository waitlist, EmailSender email, Clock clock,
                         PlatformTransactionManager txManager,
                         @Value("${ouvira.beta.invite-days:14}") int inviteDays,
                         @Value("${ouvira.app-url:http://localhost:3000}") String appUrl) {
        this.invites = invites;
        this.waitlist = waitlist;
        this.email = email;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
        this.validity = Duration.ofDays(inviteDays);
        this.appUrl = appUrl.replaceAll("/+$", "");
    }

    /** Convida as {@code count} pessoas confirmadas mais antigas da lista que ainda não têm convite nem conta. */
    public List<InviteResponse> inviteNext(int count) {
        List<Issued> issued = tx.execute(status -> {
            List<Long> ids = invites.lockNextToInvite(count);
            Map<Long, WaitlistEntry> byId = waitlist.findAllById(ids).stream()
                    .collect(Collectors.toMap(WaitlistEntry::getId, Function.identity()));
            Instant now = clock.instant();
            List<Issued> out = new ArrayList<>();
            for (Long id : ids) {
                WaitlistEntry w = byId.get(id);
                String code = InviteCodes.generate();
                Invite saved = invites.save(new Invite(w.getId(), w.getEmail(),
                        InviteCodes.hash(InviteCodes.normalize(code)), now, now.plus(validity)));
                out.add(new Issued(saved, code));
            }
            return out;
        });
        log.info("Convites criados: {}", issued.size());
        return issued.stream().map(this::send).toList();
    }

    /**
     * Convida um e-mail específico, mesmo fora da lista de espera. Se já há convite pendente ou expirado para ele,
     * renova (código novo, mesma lógica do reenvio); se foi revogado ou não existe, cria um novo; se foi usado, 409.
     */
    public InviteResponse inviteEmail(String rawEmail) {
        String addr = rawEmail.trim().toLowerCase(Locale.ROOT);
        Invite last = invites.findFirstByEmailOrderByCreatedAtDescIdDesc(addr).orElse(null);
        if (last != null && last.status(clock.instant()) != Invite.Status.REVOKED) return resend(last.getId());
        Issued issued = tx.execute(status -> {
            Instant now = clock.instant();
            String code = InviteCodes.generate();
            Invite saved = invites.save(new Invite(null, addr, InviteCodes.hash(InviteCodes.normalize(code)), now,
                    now.plus(validity)));
            return new Issued(saved, code);
        });
        log.info("Convite direto criado: {}", issued.invite().getId());
        return send(issued);
    }

    /** Pessoas da lista de espera ainda sem convite e sem conta. */
    public long countToInvite() {
        return invites.countToInvite();
    }

    public List<InviteResponse> list(Invite.Status status) {
        Instant now = clock.instant();
        List<Invite> all = invites.findAllByOrderByCreatedAtDescIdDesc().stream()
                .filter(i -> status == null || i.status(now) == status)
                .toList();
        List<Long> waitlistIds = all.stream().map(Invite::getWaitlistId).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> sources = new HashMap<>();
        if (!waitlistIds.isEmpty()) {
            waitlist.findAllById(waitlistIds).forEach(w -> sources.put(w.getId(), w.getSource()));
        }
        return all.stream()
                .map(i -> InviteResponse.of(i, now, null, i.getWaitlistId() == null ? null : sources.get(i.getWaitlistId())))
                .toList();
    }

    /** Código novo (o anterior deixa de valer), validade renovada e e-mail de novo. */
    public InviteResponse resend(long id) {
        Issued issued = tx.execute(status -> {
            Invite invite = find(id);
            Invite.Status st = invite.status(clock.instant());
            if (st == Invite.Status.USED) throw new ConflictException("Este convite já foi usado.");
            if (st == Invite.Status.REVOKED) throw new ConflictException("Este convite foi revogado.");
            String code = InviteCodes.generate();
            Instant now = clock.instant();
            invite.renew(InviteCodes.hash(InviteCodes.normalize(code)), now.plus(validity));
            return new Issued(invites.save(invite), code);
        });
        return send(issued);
    }

    public InviteResponse revoke(long id) {
        return tx.execute(status -> {
            Invite invite = find(id);
            Instant now = clock.instant();
            if (invite.status(now) == Invite.Status.USED) throw new ConflictException("Este convite já foi usado.");
            invite.revoke(now);
            return InviteResponse.of(invites.save(invite), now, null);
        });
    }

    String link(String code) {
        return appUrl + "/entrar?convite=" + code;
    }

    private InviteResponse send(Issued issued) {
        Invite invite = issued.invite();
        String link = link(issued.code());
        try {
            email.sendInvite(invite.getEmail(), issued.code(), link, invite.getExpiresAt());
            Instant now = clock.instant();
            invite = tx.execute(status -> {
                Invite fresh = find(issued.invite().getId());
                fresh.markSent(now);
                return invites.save(fresh);
            });
        } catch (RuntimeException e) {
            log.warn("Não foi possível enviar o convite {}: {}", invite.getId(), e.getMessage());
        }
        return InviteResponse.of(invite, clock.instant(), link);
    }

    private Invite find(long id) {
        return invites.findById(id).orElseThrow(() -> new NotFoundException("Convite não encontrado."));
    }
}
