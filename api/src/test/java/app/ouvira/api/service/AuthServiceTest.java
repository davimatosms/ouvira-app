package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.AuthResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.InviteException;
import app.ouvira.api.exception.UnauthorizedException;
import app.ouvira.api.model.AppUser;
import app.ouvira.api.provider.CaptchaVerifier;
import app.ouvira.api.provider.GoogleIdentity;
import app.ouvira.api.provider.GoogleTokenVerifier;
import app.ouvira.api.repository.AppUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final GoogleTokenVerifier google = mock(GoogleTokenVerifier.class);
    private final CaptchaVerifier captcha = mock(CaptchaVerifier.class);
    private final LoginCodeService codes = mock(LoginCodeService.class);
    private final JwtService jwt = mock(JwtService.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private final BetaAccessService beta = mock(BetaAccessService.class);
    private final AuthService service = new AuthService(users, google, captcha, codes, jwt, beta, clock);

    AuthServiceTest() {
        when(users.save(any(AppUser.class))).thenAnswer(i -> {
            AppUser u = i.getArgument(0);
            try {
                java.lang.reflect.Field f = AppUser.class.getDeclaredField("id");
                f.setAccessible(true);
                if (f.get(u) == null) f.set(u, 1L);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            return u;
        });
        when(jwt.issue(any())).thenReturn("jwt");
    }

    @Test
    void googleCriaUsuarioNovo() {
        when(google.verify("tok")).thenReturn(new GoogleIdentity("sub1", "Ana@Exemplo.com", true, "Ana", "http://foto"));
        when(users.findByGoogleSub("sub1")).thenReturn(Optional.empty());
        when(users.findByEmail("ana@exemplo.com")).thenReturn(Optional.empty());

        AuthResponse r = service.loginWithGoogle("tok");

        assertThat(r.token()).isEqualTo("jwt");
        assertThat(r.user().email()).isEqualTo("ana@exemplo.com");
        assertThat(r.user().name()).isEqualTo("Ana");
        assertThat(r.user().avatarUrl()).isEqualTo("http://foto");
    }

    @Test
    void googleLigaContaExistentePorEmailVerificado() {
        AppUser existing = new AppUser("ana@exemplo.com");
        existing.setName("Ana Já Cadastrada");
        when(google.verify("tok")).thenReturn(new GoogleIdentity("sub1", "ana@exemplo.com", true, "Outro Nome", null));
        when(users.findByGoogleSub("sub1")).thenReturn(Optional.empty());
        when(users.findByEmail("ana@exemplo.com")).thenReturn(Optional.of(existing));

        service.loginWithGoogle("tok");

        assertThat(existing.getGoogleSub()).isEqualTo("sub1");
        assertThat(existing.getName()).isEqualTo("Ana Já Cadastrada");
        assertThat(existing.getLastLoginAt()).isEqualTo(clock.instant());
    }

    @Test
    void googleRejeitaEmailNaoVerificadoETokenInvalido() {
        when(google.verify("a")).thenReturn(new GoogleIdentity("s", "x@y.com", false, null, null));
        assertThatThrownBy(() -> service.loginWithGoogle("a")).isInstanceOf(UnauthorizedException.class);
        when(google.verify("b")).thenThrow(new IllegalArgumentException("ruim"));
        assertThatThrownBy(() -> service.loginWithGoogle("b")).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void startComCaptchaInvalidoNaoEnviaCodigo() {
        when(captcha.verify("x")).thenReturn(false);
        assertThatThrownBy(() -> service.startEmail("ana@exemplo.com", "x")).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(codes);
    }

    @Test
    void startNormalizaEmail() {
        when(captcha.verify("x")).thenReturn(true);
        service.startEmail("  Ana@Exemplo.COM ", "x");
        verify(codes).start("ana@exemplo.com");
    }

    @Test
    void verifyComCodigoRuimDa400Generico() {
        when(codes.verify("ana@exemplo.com", "000000")).thenReturn(false);
        assertThatThrownBy(() -> service.verifyEmail("ana@exemplo.com", "000000"))
                .isInstanceOf(BadRequestException.class).hasMessage("Código inválido ou expirado.");
    }

    @Test
    void verifyCriaUsuarioSemNome() {
        when(codes.verify("ana@exemplo.com", "123456")).thenReturn(true);
        when(users.findByEmail("ana@exemplo.com")).thenReturn(Optional.empty());
        AuthResponse r = service.verifyEmail("ana@exemplo.com", "123456");
        assertThat(r.user().name()).isNull();
        assertThat(r.token()).isEqualTo("jwt");
    }

    // ---- beta fechado ----

    @Test
    void googleUsuarioNovoPassaPeloConviteEConsome() {
        when(google.verify("tok")).thenReturn(new GoogleIdentity("sub1", "ana@exemplo.com", true, "Ana", null));
        when(users.findByGoogleSub("sub1")).thenReturn(Optional.empty());
        when(users.findByEmail("ana@exemplo.com")).thenReturn(Optional.empty());

        service.loginWithGoogle("tok", "ABCD-EFGH-JKMN-PQRS");

        verify(beta).admit("ana@exemplo.com", "ABCD-EFGH-JKMN-PQRS");
    }

    @Test
    void googleUsuarioExistenteNaoPrecisaDeConvite() {
        when(google.verify("tok")).thenReturn(new GoogleIdentity("sub1", "ana@exemplo.com", true, "Ana", null));
        when(users.findByGoogleSub("sub1")).thenReturn(Optional.of(new AppUser("ana@exemplo.com")));

        service.loginWithGoogle("tok", null);

        verifyNoInteractions(beta);
    }

    @Test
    void googleSemConviteNaoCriaConta() {
        when(google.verify("tok")).thenReturn(new GoogleIdentity("sub1", "ana@exemplo.com", true, "Ana", null));
        when(users.findByGoogleSub("sub1")).thenReturn(Optional.empty());
        when(users.findByEmail("ana@exemplo.com")).thenReturn(Optional.empty());
        doThrow(new InviteException(InviteException.Code.INVITE_REQUIRED)).when(beta).admit("ana@exemplo.com", null);

        assertThatThrownBy(() -> service.loginWithGoogle("tok", null))
                .isInstanceOf(InviteException.class)
                .extracting("code").isEqualTo(InviteException.Code.INVITE_REQUIRED);
        verify(users, never()).save(any());
    }

    @Test
    void startNoBetaConfereConviteAntesDeMandarCodigo() {
        when(captcha.verify("x")).thenReturn(true);
        when(beta.isInviteOnly()).thenReturn(true);
        when(users.findByEmail("ana@exemplo.com")).thenReturn(Optional.empty());
        doThrow(new InviteException(InviteException.Code.INVITE_REQUIRED)).when(beta).check("ana@exemplo.com", null);

        assertThatThrownBy(() -> service.startEmail("ana@exemplo.com", "x", null)).isInstanceOf(InviteException.class);
        verifyNoInteractions(codes);
    }

    @Test
    void startNoBetaComContaExistenteNaoConfereConvite() {
        when(captcha.verify("x")).thenReturn(true);
        when(beta.isInviteOnly()).thenReturn(true);
        when(users.findByEmail("ana@exemplo.com")).thenReturn(Optional.of(new AppUser("ana@exemplo.com")));

        service.startEmail("ana@exemplo.com", "x", null);

        verify(beta, never()).check(any(), any());
        verify(codes).start("ana@exemplo.com");
    }

    @Test
    void verifyUsuarioNovoConsomeConvite() {
        when(codes.verify("ana@exemplo.com", "123456")).thenReturn(true);
        when(users.findByEmail("ana@exemplo.com")).thenReturn(Optional.empty());

        service.verifyEmail("ana@exemplo.com", "123456", "abcd efgh jkmn pqrs");

        verify(beta).admit("ana@exemplo.com", "abcd efgh jkmn pqrs");
    }

    @Test
    void refreshEmiteTokenNovoSemMexerNoLogin() {
        AppUser ana = new AppUser("ana@exemplo.com");
        try {
            java.lang.reflect.Field f = AppUser.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(ana, 7L);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        when(users.findById(7L)).thenReturn(Optional.of(ana));

        AuthResponse r = service.refresh(7L);

        assertThat(r.token()).isEqualTo("jwt");
        assertThat(r.user().email()).isEqualTo("ana@exemplo.com");
        verify(jwt).issue(ana);
        verify(users, never()).save(any());
    }

    @Test
    void refreshDeContaApagadaDa401() {
        when(users.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refresh(7L)).isInstanceOf(UnauthorizedException.class);
    }
}
