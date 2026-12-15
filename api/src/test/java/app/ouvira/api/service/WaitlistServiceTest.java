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
import org.springframework.test.util.ReflectionTestUtils;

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
    void origemCompletaEhLimpaESoOHostDoReferrerFica() {
        when(repo.findByEmail("caio@exemplo.com")).thenReturn(Optional.empty());

        service.join("caio@exemplo.com", new WaitlistService.Origin("TabNews", "Post", "Beta Dez!",
                "https://www.TabNews.com.br/davi/ouvira?ref=abc#x"));

        ArgumentCaptor<WaitlistEntry> saved = ArgumentCaptor.forClass(WaitlistEntry.class);
        verify(repo).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getSource()).isEqualTo("tabnews");
        assertThat(saved.getValue().getUtmMedium()).isEqualTo("post");
        assertThat(saved.getValue().getUtmCampaign()).isEqualTo("betadez");
        assertThat(saved.getValue().getReferrer()).isEqualTo("tabnews.com.br");
    }

    @Test
    void referrerViraSoOHostOuNada() {
        assertThat(WaitlistService.referrerHost("https://user:senha@news.ycombinator.com:443/item?id=1")).isEqualTo("news.ycombinator.com");
        assertThat(WaitlistService.referrerHost("android-app://com.linkedin.android/")).isEqualTo("com.linkedin.android");
        assertThat(WaitlistService.referrerHost("localhost")).isNull();
        assertThat(WaitlistService.referrerHost("<script>")).isNull();
        assertThat(WaitlistService.referrerHost("  ")).isNull();
        assertThat(WaitlistService.referrerHost(null)).isNull();
        assertThat(WaitlistService.sanitizeTag("a".repeat(300))).hasSize(60);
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

        assertThat(service.join("ANA@exemplo.com", (String) null)).isEqualTo(JoinResult.ALREADY_EXISTS);

        verify(repo, never()).saveAndFlush(any());
        verifyNoInteractions(email);
    }

    @Test
    void corridaNoBancoViraDuplicado() {
        when(repo.findByEmail(anyString())).thenReturn(Optional.empty());
        when(repo.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));

        assertThat(service.join("a@b.com", (String) null)).isEqualTo(JoinResult.ALREADY_EXISTS);
        verifyNoInteractions(email);
    }

    @Test
    void confirmaMarcaConfirmedAtEDevolveIndicacaoEPosicao() {
        WaitlistEntry entry = new WaitlistEntry("a@b.com", "tok", null);
        ReflectionTestUtils.setField(entry, "id", 7L);
        when(repo.findByConfirmToken("tok")).thenReturn(Optional.of(entry));
        when(repo.saveAndFlush(entry)).thenReturn(entry);
        when(repo.countConfirmedReferrals(7L)).thenReturn(2L);
        when(repo.queuePosition(7L)).thenReturn(Optional.of(3L));

        WaitlistService.ConfirmStatus st = service.confirm("tok");

        assertThat(entry.isConfirmed()).isTrue();
        verify(repo).saveAndFlush(entry);
        assertThat(st.refCode()).matches("[a-z2-9]{8}").isEqualTo(entry.getRefCode());
        assertThat(st.referrals()).isEqualTo(2);
        assertThat(st.position()).isEqualTo(3L);
    }

    @Test
    void confirmarDeNovoSoLe() {
        WaitlistEntry entry = new WaitlistEntry("a@b.com", "tok", null);
        ReflectionTestUtils.setField(entry, "id", 7L);
        entry.confirm();
        entry.setRefCode("abcd2345");
        when(repo.findByConfirmToken("tok")).thenReturn(Optional.of(entry));
        when(repo.queuePosition(7L)).thenReturn(Optional.empty());

        WaitlistService.ConfirmStatus st = service.confirm("tok");

        verify(repo, never()).saveAndFlush(any());
        assertThat(st.refCode()).isEqualTo("abcd2345");
        assertThat(st.position()).isNull();
    }

    @Test
    void novaInscricaoGanhaCodigoEGuardaQuemIndicou() {
        WaitlistEntry quemIndicou = new WaitlistEntry("ze@exemplo.com", "t0", null);
        ReflectionTestUtils.setField(quemIndicou, "id", 42L);
        when(repo.findByEmail("lia@exemplo.com")).thenReturn(Optional.empty());
        when(repo.findByRefCode("zezinho2")).thenReturn(Optional.of(quemIndicou));

        service.join("lia@exemplo.com", new WaitlistService.Origin("tabnews", null, null, null, " ZeZinho2 "));

        ArgumentCaptor<WaitlistEntry> saved = ArgumentCaptor.forClass(WaitlistEntry.class);
        verify(repo).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getReferredBy()).isEqualTo(42L);
        assertThat(saved.getValue().getRefCode()).matches("[a-z2-9]{8}");
    }

    @Test
    void codigoDeIndicacaoInvalidoOuDesconhecidoEhIgnorado() {
        when(repo.findByEmail(anyString())).thenReturn(Optional.empty());
        when(repo.findByRefCode(anyString())).thenReturn(Optional.empty());

        service.join("m@exemplo.com", new WaitlistService.Origin(null, null, null, null, "naoexiste"));
        service.join("n@exemplo.com", new WaitlistService.Origin(null, null, null, null, "<script>"));

        ArgumentCaptor<WaitlistEntry> saved = ArgumentCaptor.forClass(WaitlistEntry.class);
        verify(repo, times(2)).saveAndFlush(saved.capture());
        assertThat(saved.getAllValues()).allSatisfy(e -> assertThat(e.getReferredBy()).isNull());
        verify(repo, times(1)).findByRefCode(anyString()); // "<script>" nem chega a ser buscado
        assertThat(WaitlistService.sanitizeRef("abc")).isNull();
        assertThat(WaitlistService.sanitizeRef("ab-cd")).isNull();
        assertThat(WaitlistService.sanitizeRef(" ABCD2345 ")).isEqualTo("abcd2345");
    }

    @Test
    void tokenInvalidoLancaNotFound() {
        when(repo.findByConfirmToken("x")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.confirm("x")).isInstanceOf(NotFoundException.class);
    }
}
