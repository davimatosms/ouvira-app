package app.ouvira.api.service;

import app.ouvira.api.config.security.AdminAccess;
import app.ouvira.api.exception.InviteException;
import app.ouvira.api.exception.InviteException.Code;
import app.ouvira.api.model.Invite;
import app.ouvira.api.repository.InviteRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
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
    private final AdminAccess admins;
    private final Clock clock;
    private final boolean inviteOnly;

    public BetaAccessService(InviteRepository invites, AdminAccess admins, Clock clock,
                             @Value("${ouvira.beta.invite-only:false}") boolean inviteOnly) {
        this.invites = invites;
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

    /**
     * Devolve o convite pendente a consumir, ou null quando não precisa de convite.
     *
     * <p>Com código: o estado do convite decide o erro e, se estiver pendente, ele só vale para o e-mail
     * convidado ({@code INVITE_EMAIL_MISMATCH}, sem dizer qual é). Sem código: só o convite pendente do
     * próprio e-mail serve; qualquer outro caso (fora da lista, na lista sem convite, convite expirado, usado
     * ou revogado) vira {@code INVITE_REQUIRED}, com a mesma consulta, para não revelar quem está na lista.
     */
    private Invite resolve(String email, String inviteCode) {
        if (!inviteOnly || admins.isAdmin(email)) return null;
        Instant now = clock.instant();
        if (inviteCode == null || inviteCode.isBlank()) {
            return invites.findFirstByEmailOrderByCreatedAtDescIdDesc(normalizeEmail(email))
                    .filter(i -> i.status(now) == Invite.Status.PENDING)
                    .orElseThrow(() -> new InviteException(Code.INVITE_REQUIRED));
        }
        String code = InviteCodes.normalize(inviteCode);
        Invite invite = code == null ? null : invites.findByCodeHash(InviteCodes.hash(code)).orElse(null);
        if (invite == null) throw new InviteException(Code.INVITE_INVALID);
        switch (invite.status(now)) {
            case USED -> throw new InviteException(Code.INVITE_ALREADY_USED);
            case EXPIRED -> throw new InviteException(Code.INVITE_EXPIRED);
            case REVOKED -> throw new InviteException(Code.INVITE_INVALID);
            case PENDING -> { }
        }
        if (!normalizeEmail(invite.getEmail()).equals(normalizeEmail(email))) {
            throw new InviteException(Code.INVITE_EMAIL_MISMATCH);
        }
        return invite;
    }

    static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
