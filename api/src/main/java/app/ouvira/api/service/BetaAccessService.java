package app.ouvira.api.service;

import app.ouvira.api.config.security.AdminAccess;
import app.ouvira.api.exception.InviteException;
import app.ouvira.api.exception.InviteException.Code;
import app.ouvira.api.model.Invite;
import app.ouvira.api.repository.InviteRepository;
import app.ouvira.api.repository.WaitlistRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Porta do beta fechado ({@code ouvira.beta.invite-only}). Só vale para quem ainda não tem conta:
 * o {@link AuthService} chama {@link #check} no início do login por e-mail e {@link #admit} quando vai
 * criar a conta. Admins ({@code ouvira.admin.emails}) passam direto.
 */
@Service
public class BetaAccessService {

    private final InviteRepository invites;
    private final WaitlistRepository waitlist;
    private final AdminAccess admins;
    private final Clock clock;
    private final boolean inviteOnly;

    public BetaAccessService(InviteRepository invites, WaitlistRepository waitlist, AdminAccess admins, Clock clock,
                             @Value("${ouvira.beta.invite-only:false}") boolean inviteOnly) {
        this.invites = invites;
        this.waitlist = waitlist;
        this.admins = admins;
        this.clock = clock;
        this.inviteOnly = inviteOnly;
    }

    public boolean isInviteOnly() {
        return inviteOnly;
    }

    /** Confere se o e-mail pode criar conta, sem consumir o convite. Lança {@link InviteException}. */
    public void check(String email, String inviteCode) {
        resolve(email, inviteCode);
    }

    /** Confere e consome o convite (na transação do login). */
    public void admit(String email, String inviteCode) {
        Invite invite = resolve(email, inviteCode);
        if (invite != null && invites.markUsed(invite.getId(), email, clock.instant()) == 0) {
            throw new InviteException(Code.INVITE_ALREADY_USED); // outro login usou ao mesmo tempo
        }
    }

    /** Devolve o convite pendente a consumir, ou null quando não precisa de convite. */
    private Invite resolve(String email, String inviteCode) {
        if (!inviteOnly || admins.isAdmin(email)) return null;
        Invite invite;
        if (inviteCode != null && !inviteCode.isBlank()) {
            String code = InviteCodes.normalize(inviteCode);
            invite = code == null ? null : invites.findByCodeHash(InviteCodes.hash(code)).orElse(null);
            if (invite == null) throw new InviteException(Code.INVITE_INVALID);
        } else {
            invite = invites.findFirstByEmailOrderByCreatedAtDescIdDesc(email).orElse(null);
            if (invite == null) {
                throw new InviteException(waitlist.findByEmail(email).isPresent() ? Code.NOT_INVITED_YET : Code.INVITE_REQUIRED);
            }
        }
        Instant now = clock.instant();
        return switch (invite.status(now)) {
            case PENDING -> invite;
            case USED -> throw new InviteException(Code.INVITE_ALREADY_USED);
            case EXPIRED -> throw new InviteException(Code.INVITE_EXPIRED);
            case REVOKED -> throw new InviteException(Code.INVITE_INVALID);
        };
    }
}
