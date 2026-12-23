package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.any;
import org.springframework.context.ApplicationEventPublisher;
import org.mockito.InOrder;
import app.ouvira.api.provider.BillingProvider;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.config.security.AdminAccess;
import app.ouvira.api.config.security.TokenVersions;
import app.ouvira.api.dto.MeResponse;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final UsageService usage = mock(UsageService.class);
    private final PlanService plans = mock(PlanService.class);
    private final AudioService audio = mock(AudioService.class);
    private final BillingService billing = mock(BillingService.class);
    private final UserService service = new UserService(users, usage, audio, plans,
            mock(AdminAccess.class), mock(TokenVersions.class), billing, 120);

    private static AppUser ana() {
        AppUser u = new AppUser("ana@exemplo.com");
        ReflectionTestUtils.setField(u, "id", 7L);
        return u;
    }

    @Test
    void meMostraOsMinutosDeHojeComAMesmaContaDoEnvio() {
        when(users.findById(7L)).thenReturn(Optional.of(ana()));
        when(plans.monthlyMinutes(7L)).thenReturn(300);
        when(usage.secondsEnqueuedToday(7L)).thenReturn(100 * 60L + 1); // 100 min e 1 s: conta como 101

        MeResponse.Usage u = service.me(7).usage();

        assertThat(u.minutesToday()).isEqualTo(101);
        assertThat(u.dailyLimit()).isEqualTo(120);
        assertThat(u.minutesLimit()).isEqualTo(300);
    }

    @Test
    void semEnvioHojeSaoZeroMinutos() {
        when(users.findById(7L)).thenReturn(Optional.of(ana()));
        when(usage.secondsEnqueuedToday(7L)).thenReturn(0L);

        assertThat(service.me(7).usage().minutesToday()).isZero();
    }

    @Test
    void excluirCancelaAAssinaturaAntesDeApagar() {
        AppUser u = ana();
        when(users.findById(7L)).thenReturn(Optional.of(u));
        ReflectionTestUtils.setField(service, "events", mock(ApplicationEventPublisher.class));

        service.delete(7);

        InOrder order = inOrder(billing, audio, users);
        order.verify(billing).cancelAllOf(7L);
        order.verify(audio).deleteAllOf(7L);
        order.verify(users).delete(u);
    }

    @Test
    void cancelamentoQueFalhaNaoApagaNada() {
        when(users.findById(7L)).thenReturn(Optional.of(ana()));
        doThrow(new ConflictException(BillingProvider.CANCEL_FAILED)).when(billing).cancelAllOf(7L);

        assertThatThrownBy(() -> service.delete(7)).isInstanceOf(ConflictException.class)
                .hasMessageContaining("sua conta não foi excluída");

        verifyNoInteractions(audio);
        verify(users, never()).delete(any());
    }
}
