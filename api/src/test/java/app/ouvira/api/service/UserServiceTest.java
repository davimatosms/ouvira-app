package app.ouvira.api.service;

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
    private final UserService service = new UserService(users, usage, mock(AudioService.class), plans,
            mock(AdminAccess.class), mock(TokenVersions.class), 120);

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
}
