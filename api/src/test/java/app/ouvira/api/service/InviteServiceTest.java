package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.InviteResponse;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Invite;
import app.ouvira.api.model.WaitlistEntry;
import app.ouvira.api.repository.InviteRepository;
import app.ouvira.api.repository.WaitlistRepository;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;

class InviteServiceTest {

    static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    InviteRepository invites = mock(InviteRepository.class);
    WaitlistRepository waitlist = mock(WaitlistRepository.class);
    EmailSender email = mock(EmailSender.class);
    InviteService service = new InviteService(invites, waitlist, email, Clock.fixed(NOW, ZoneOffset.UTC),
            mock(PlatformTransactionManager.class), 14, "https://ouvira.app/");

    static <T> T withId(T entity, long id) {
        try {
            Field f = entity.getClass().getDeclaredField("id");
            f.setAccessible(true);
            f.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return entity;
    }

    @BeforeEach
    void setUp() {
        when(invites.save(any(Invite.class))).thenAnswer(i -> {
            Invite inv = i.getArgument(0);
            return inv.getId() == null ? withId(inv, 100L + inv.getWaitlistId()) : inv;
        });
    }

    @Test
    void convidaNaOrdemDaListaEMandaEmail() {
        when(invites.lockNextToInvite(2)).thenReturn(List.of(2L, 1L));
        when(waitlist.findAllById(List.of(2L, 1L))).thenReturn(List.of(
                withId(new WaitlistEntry("um@x.com", "t1", null), 1L),
                withId(new WaitlistEntry("dois@x.com", "t2", null), 2L)));
        when(invites.findById(anyLong())).thenAnswer(i -> {
            long id = i.getArgument(0);
            return Optional.of(withId(new Invite(id - 100, id == 102 ? "dois@x.com" : "um@x.com", "h", NOW, NOW.plus(Duration.ofDays(14))), id));
        });

        List<InviteResponse> out = service.inviteNext(2);

        assertThat(out).extracting(InviteResponse::email).containsExactly("dois@x.com", "um@x.com");
        assertThat(out).allSatisfy(r -> {
            assertThat(r.status()).isEqualTo(Invite.Status.PENDING);
            assertThat(r.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(14)));
            assertThat(r.link()).matches("https://ouvira\\.app/entrar\\?convite=[A-Z2-9]{4}(-[A-Z2-9]{4}){3}");
            assertThat(r.sentAt()).isEqualTo(NOW);
        });
        verify(email).sendInvite(eq("dois@x.com"), any(), eq(out.get(0).link()), eq(NOW.plus(Duration.ofDays(14))));
        verify(email).sendInvite(eq("um@x.com"), any(), eq(out.get(1).link()), any());
    }

    @Test
    void guardaSoOHashDoCodigo() {
        when(invites.lockNextToInvite(1)).thenReturn(List.of(1L));
        when(waitlist.findAllById(List.of(1L))).thenReturn(List.of(withId(new WaitlistEntry("um@x.com", "t1", null), 1L)));
        when(invites.findById(101L)).thenReturn(Optional.of(withId(new Invite(1L, "um@x.com", "h", NOW, NOW), 101L)));

        InviteResponse r = service.inviteNext(1).get(0);
        String code = r.link().substring(r.link().indexOf('=') + 1);

        ArgumentCaptor<Invite> saved = ArgumentCaptor.forClass(Invite.class);
        verify(invites, atLeastOnce()).save(saved.capture());
        assertThat(saved.getAllValues().get(0).getCodeHash()).isEqualTo(InviteCodes.hash(InviteCodes.normalize(code)));
    }

    @Test
    void falhaNoEmailNaoDerrubaOConvite() {
        when(invites.lockNextToInvite(1)).thenReturn(List.of(1L));
        when(waitlist.findAllById(List.of(1L))).thenReturn(List.of(withId(new WaitlistEntry("um@x.com", "t1", null), 1L)));
        doThrow(new RuntimeException("smtp fora")).when(email).sendInvite(any(), any(), any(), any());

        List<InviteResponse> out = service.inviteNext(1);

        assertThat(out).hasSize(1);
        assertThat(out.get(0).sentAt()).isNull();
        assertThat(out.get(0).link()).isNotNull();
    }

    @Test
    void ninguemParaConvidarDevolveListaVazia() {
        when(invites.lockNextToInvite(5)).thenReturn(List.of());
        when(waitlist.findAllById(List.of())).thenReturn(List.of());
        assertThat(service.inviteNext(5)).isEmpty();
        verifyNoInteractions(email);
    }

    @Test
    void reenviarGeraCodigoNovoERenovaValidade() {
        Invite inv = withId(new Invite(1L, "um@x.com", "hash-antigo", NOW.minus(Duration.ofDays(20)), NOW.minus(Duration.ofDays(6))), 5L);
        when(invites.findById(5L)).thenReturn(Optional.of(inv));

        InviteResponse r = service.resend(5L);

        assertThat(inv.getCodeHash()).isNotEqualTo("hash-antigo");
        assertThat(r.status()).isEqualTo(Invite.Status.PENDING);
        assertThat(r.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(14)));
        verify(email).sendInvite(eq("um@x.com"), any(), eq(r.link()), any());
    }

    @Test
    void reenviarUsadoOuRevogadoDa409() {
        Invite revoked = withId(new Invite(1L, "um@x.com", "h", NOW, NOW.plusSeconds(60)), 5L);
        revoked.revoke(NOW);
        when(invites.findById(5L)).thenReturn(Optional.of(revoked));
        assertThatThrownBy(() -> service.resend(5L)).isInstanceOf(ConflictException.class);
    }

    @Test
    void revogarEIdempotenteENaoAchaDa404() {
        Invite inv = withId(new Invite(1L, "um@x.com", "h", NOW, NOW.plusSeconds(60)), 5L);
        when(invites.findById(5L)).thenReturn(Optional.of(inv));

        assertThat(service.revoke(5L).status()).isEqualTo(Invite.Status.REVOKED);
        assertThat(service.revoke(5L).revokedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> service.revoke(99L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void listaFiltraPorStatus() {
        Invite pending = withId(new Invite(1L, "a@x.com", "h1", NOW, NOW.plusSeconds(60)), 1L);
        Invite expired = withId(new Invite(2L, "b@x.com", "h2", NOW, NOW.minusSeconds(1)), 2L);
        when(invites.findAllByOrderByCreatedAtDescIdDesc()).thenReturn(List.of(pending, expired));

        assertThat(service.list(Invite.Status.EXPIRED)).extracting(InviteResponse::email).containsExactly("b@x.com");
        assertThat(service.list(null)).hasSize(2).allSatisfy(r -> assertThat(r.link()).isNull());
    }
}
