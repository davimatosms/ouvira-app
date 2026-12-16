package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.provider.CaptchaVerifier;
import org.junit.jupiter.api.Test;

class WaitlistCaptchaTest {

    private final CaptchaVerifier verifier = mock(CaptchaVerifier.class);

    @Test
    void desligadoNaoConsultaOTurnstile() {
        assertThatCode(() -> new WaitlistCaptcha(verifier, false).check(null)).doesNotThrowAnyException();
        verifyNoInteractions(verifier);
    }

    @Test
    void ligadoAceitaTokenValido() {
        when(verifier.verify("ok")).thenReturn(true);
        assertThatCode(() -> new WaitlistCaptcha(verifier, true).check("ok")).doesNotThrowAnyException();
    }

    @Test
    void ligadoRecusaTokenInvalidoOuAusente() {
        when(verifier.verify("ruim")).thenReturn(false);
        WaitlistCaptcha guard = new WaitlistCaptcha(verifier, true);
        assertThatThrownBy(() -> guard.check("ruim")).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("você é uma pessoa");
        assertThatThrownBy(() -> guard.check(null)).isInstanceOf(BadRequestException.class);
    }
}
