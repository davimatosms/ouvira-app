package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.WaitlistEntry;
import app.ouvira.api.repository.WaitlistRepository;
import app.ouvira.api.service.WaitlistService.JoinResult;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

class WaitlistServiceTest {

    private final WaitlistRepository repo = mock(WaitlistRepository.class);
    private final EmailSender email = mock(EmailSender.class);
    private final WaitlistService service = new WaitlistService(repo, email, "https://app.test/");

    @Test
    void novoEmailEhNormalizadoSalvoEConfirmacaoEnviada() {
        when(repo.findByEmail("ana@exemplo.com")).thenReturn(Optional.empty());

        assertThat(service.join("  Ana@Exemplo.COM ", "hero")).isEqualTo(JoinResult.CREATED);

        ArgumentCaptor<WaitlistEntry> saved = ArgumentCaptor.forClass(WaitlistEntry.class);
        verify(repo).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("ana@exemplo.com");
        assertThat(saved.getValue().getConfirmToken()).hasSizeGreaterThanOrEqualTo(40);
        assertThat(saved.getValue().getSource()).isEqualTo("hero");
        verify(email).sendWaitlistConfirmation(eq("ana@exemplo.com"),
                eq("https://app.test/lista-de-espera/confirmar/?token=" + saved.getValue().getConfirmToken()));
    }

    @Test
    void falhaNoEnvioDoEmailNaoDerrubaOCadastro() {
        when(repo.findByEmail("bia@exemplo.com")).thenReturn(Optional.empty());
        doThrow(new org.springframework.mail.MailSendException("cota do SMTP"))
                .when(email).sendWaitlistConfirmation(anyString(), anyString());

        assertThat(service.join("bia@exemplo.com", "hero")).isEqualTo(JoinResult.CREATED);
        verify(repo).saveAndFlush(any(WaitlistEntry.class));
    }

    @Test
    void linkDaPaginaCodificaOToken() {
        assertThat(service.confirmPageUrl("a+b/c=")).isEqualTo("https://app.test/lista-de-espera/confirmar/?token=a%2Bb%2Fc%3D");
    }

    @Test
    void origemEhSanitizada() {
        assertThat(WaitlistService.sanitizeSource("LinkedIn")).isEqualTo("linkedin");
        assertThat(WaitlistService.sanitizeSource(" x.com/<b>Ola</b> ")).isEqualTo("x.combolab");
        assertThat(WaitlistService.sanitizeSource("a".repeat(60))).hasSize(40);
        assertThat(WaitlistService.sanitizeSource("  !!! ")).isNull();
        assertThat(WaitlistService.sanitizeSource(null)).isNull();
        assertThat(WaitlistService.sanitizeSource("news_letter-1.2")).isEqualTo("news_letter-1.2");
    }

    @Test
    void emailExistenteNaoDuplicaNemReenvia() {
        when(repo.findByEmail("ana@exemplo.com"))
                .thenReturn(Optional.of(new WaitlistEntry("ana@exemplo.com", "t", null)));

        assertThat(service.join("ANA@exemplo.com", null)).isEqualTo(JoinResult.ALREADY_EXISTS);

        verify(repo, never()).saveAndFlush(any());
        verifyNoInteractions(email);
    }

    @Test
    void corridaNoBancoViraDuplicado() {
        when(repo.findByEmail(anyString())).thenReturn(Optional.empty());
        when(repo.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));

        assertThat(service.join("a@b.com", null)).isEqualTo(JoinResult.ALREADY_EXISTS);
        verifyNoInteractions(email);
    }

    @Test
    void confirmaMarcaConfirmedAt() {
        WaitlistEntry entry = new WaitlistEntry("a@b.com", "tok", null);
        when(repo.findByConfirmToken("tok")).thenReturn(Optional.of(entry));

        service.confirm("tok");

        assertThat(entry.isConfirmed()).isTrue();
        verify(repo).save(entry);
    }

    @Test
    void tokenInvalidoLancaNotFound() {
        when(repo.findByConfirmToken("x")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.confirm("x")).isInstanceOf(NotFoundException.class);
    }
}
