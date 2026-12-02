package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.config.security.AdminAccess;
import app.ouvira.api.exception.InviteException;
import app.ouvira.api.exception.InviteException.Code;
import app.ouvira.api.model.Invite;
import app.ouvira.api.repository.InviteRepository;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BetaAccessServiceTest {

    static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");
    static final String CODE = "ABCD-EFGH-JKMN-PQRS";
    static final String HASH = InviteCodes.hash("ABCDEFGHJKMNPQRS");

    InviteRepository invites = mock(InviteRepository.class);
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    BetaAccessService beta = new BetaAccessService(invites, new AdminAccess("admin@ouvira.app"), clock, true);

    static Invite invite(long id, Instant expiresAt) {
        Invite i = new Invite(1L, "ana@exemplo.com", HASH, NOW.minus(Duration.ofDays(1)), expiresAt);
        try {
            Field f = Invite.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(i, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return i;
    }

    private void expectCode(Runnable r, Code code) {
        assertThatThrownBy(r::run).isInstanceOf(InviteException.class).extracting("code").isEqualTo(code);
    }

    @Test
    void desligadoNaoExigeNada() {
        BetaAccessService open = new BetaAccessService(invites, new AdminAccess(""), clock, false);
        assertThatCode(() -> open.admit("qualquer@x.com", null)).doesNotThrowAnyException();
        verifyNoInteractions(invites);
    }

    @Test
    void adminPassaDireto() {
        assertThatCode(() -> beta.admit("Admin@Ouvira.app", null)).doesNotThrowAnyException();
        verifyNoInteractions(invites);
    }

    @Test
    void codigoValidoEConsumido() {
        when(invites.findByCodeHash(HASH)).thenReturn(Optional.of(invite(7, NOW.plusSeconds(60))));
        when(invites.markUsed(7, "ana@exemplo.com", NOW)).thenReturn(1);

        beta.admit("ana@exemplo.com", "abcd efgh jkmn pqrs");

        verify(invites).markUsed(7, "ana@exemplo.com", NOW);
    }

    @Test
    void checkNaoConsome() {
        when(invites.findByCodeHash(HASH)).thenReturn(Optional.of(invite(7, NOW.plusSeconds(60))));
        beta.check("ana@exemplo.com", CODE);
        verify(invites, never()).markUsed(anyLong(), any(), any());
    }

    @Test
    void corridaNoConsumoViraJaUsado() {
        when(invites.findByCodeHash(HASH)).thenReturn(Optional.of(invite(7, NOW.plusSeconds(60))));
        when(invites.markUsed(anyLong(), any(), any())).thenReturn(0);
        expectCode(() -> beta.admit("ana@exemplo.com", CODE), Code.INVITE_ALREADY_USED);
    }

    @Test
    void codigoInexistenteOuMalFormadoEInvalido() {
        when(invites.findByCodeHash(any())).thenReturn(Optional.empty());
        expectCode(() -> beta.admit("bia@exemplo.com", CODE), Code.INVITE_INVALID);
        expectCode(() -> beta.admit("bia@exemplo.com", "xpto"), Code.INVITE_INVALID);
    }

    @Test
    void expiradoUsadoERevogado() {
        Invite expired = invite(1, NOW);
        when(invites.findByCodeHash(HASH)).thenReturn(Optional.of(expired));
        expectCode(() -> beta.check("a@x.com", CODE), Code.INVITE_EXPIRED);

        Invite revoked = invite(2, NOW.plusSeconds(60));
        revoked.revoke(NOW);
        when(invites.findByCodeHash(HASH)).thenReturn(Optional.of(revoked));
        expectCode(() -> beta.check("a@x.com", CODE), Code.INVITE_INVALID);

        Invite used = invite(3, NOW.plusSeconds(60));
        try {
            Field f = Invite.class.getDeclaredField("usedAt");
            f.setAccessible(true);
            f.set(used, NOW);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        when(invites.findByCodeHash(HASH)).thenReturn(Optional.of(used));
        expectCode(() -> beta.check("a@x.com", CODE), Code.INVITE_ALREADY_USED);
    }

    @Test
    void semCodigoUsaOConviteDoProprioEmail() {
        when(invites.findFirstByEmailOrderByCreatedAtDescIdDesc("ana@exemplo.com"))
                .thenReturn(Optional.of(invite(9, NOW.plusSeconds(60))));
        when(invites.markUsed(9, "ana@exemplo.com", NOW)).thenReturn(1);

        beta.admit("ana@exemplo.com", null);

        verify(invites).markUsed(9, "ana@exemplo.com", NOW);
    }

    @Test
    void codigoValidoComOutroEmailNaoConsomeNemMostraOConvidado() {
        when(invites.findByCodeHash(HASH)).thenReturn(Optional.of(invite(7, NOW.plusSeconds(60))));

        assertThatThrownBy(() -> beta.admit("bia@exemplo.com", CODE))
                .isInstanceOf(InviteException.class)
                .extracting("code").isEqualTo(Code.INVITE_EMAIL_MISMATCH);
        expectCode(() -> beta.check("bia@exemplo.com", CODE), Code.INVITE_EMAIL_MISMATCH);
        assertThatThrownBy(() -> beta.admit("bia@exemplo.com", CODE)).message().doesNotContain("ana");
        verify(invites, never()).markUsed(anyLong(), any(), any());
    }

    @Test
    void comparaEmailsNormalizados() {
        when(invites.findByCodeHash(HASH)).thenReturn(Optional.of(invite(7, NOW.plusSeconds(60))));
        assertThatCode(() -> beta.check("  Ana@Exemplo.COM ", CODE)).doesNotThrowAnyException();
    }

    @Test
    void estadoDoConviteVemAntesDoEmail() {
        when(invites.findByCodeHash(HASH)).thenReturn(Optional.of(invite(1, NOW)));
        expectCode(() -> beta.check("bia@exemplo.com", CODE), Code.INVITE_EXPIRED);
    }

    @Test
    void semCodigoEsemConviteARespostaEUnica() {
        when(invites.findFirstByEmailOrderByCreatedAtDescIdDesc(any())).thenReturn(Optional.empty());
        InviteException naLista = catchInvite(() -> beta.admit("ana@exemplo.com", ""));
        InviteException foraDaLista = catchInvite(() -> beta.admit("zeca@exemplo.com", null));

        assertThat(naLista.getCode()).isEqualTo(Code.INVITE_REQUIRED);
        assertThat(foraDaLista.getCode()).isEqualTo(Code.INVITE_REQUIRED);
        assertThat(naLista.getMessage()).isEqualTo(foraDaLista.getMessage())
                .isEqualTo("O Ouvira está em beta fechado. Se você estiver na lista, vai receber o convite por e-mail.");
    }

    @Test
    void semCodigoConviteNaoPendenteTambemEInviteRequired() {
        when(invites.findFirstByEmailOrderByCreatedAtDescIdDesc("ana@exemplo.com"))
                .thenReturn(Optional.of(invite(1, NOW)));   // expirado
        expectCode(() -> beta.check("ana@exemplo.com", null), Code.INVITE_REQUIRED);
        verify(invites, never()).markUsed(anyLong(), any(), any());
    }

    private static InviteException catchInvite(Runnable r) {
        try {
            r.run();
        } catch (InviteException e) {
            return e;
        }
        throw new AssertionError("esperava InviteException");
    }
}
