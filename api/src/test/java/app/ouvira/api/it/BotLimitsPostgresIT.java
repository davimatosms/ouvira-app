package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import app.ouvira.api.dto.BotInternalDtos;
import app.ouvira.api.dto.BotSessionResponse;
import app.ouvira.api.exception.QuotaExceededException;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.service.BotService;
import app.ouvira.api.service.UploadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Limites de minutos do robô (#506) com o banco de verdade: plano, saldo do dia e o áudio gravado. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@TestPropertySource(properties = "ouvira.limits.daily-minutes-per-user=90")
class BotLimitsPostgresIT extends PostgresIT {

    @Autowired BotService bots;
    @Autowired UploadService uploads;
    @MockitoBean AudioConverter converter;

    /** {@code subscription} não tem FK para {@code app_user}: o TRUNCATE da base não a limpa e o id 1 se repete. */
    @BeforeEach
    void semAssinaturas() {
        jdbc.update("DELETE FROM subscription");
    }

    private long usuario(int usadosNoMes) {
        long id = novoUsuario("ana@x.com");
        jdbc.update("UPDATE app_user SET monthly_seconds_used = ?, usage_month = date_trunc('month', now())::date WHERE id = ?",
                usadosNoMes * 60, id);
        return id;
    }

    private void assinaPro(long userId) {
        jdbc.update("""
                INSERT INTO subscription (owner_type, owner_id, plan, billing_interval, status, provider)
                VALUES ('USER', ?, 'PRO', 'mensal', 'ativa', 'fake')""", userId);
    }

    private long pedeRobo(long userId) {
        BotSessionResponse s = bots.join(userId, "https://meet.google.com/abc-defg-hij", null);
        return jdbc.queryForObject("SELECT id FROM bot_session WHERE public_id = ?", Long.class, s.id());
    }

    private static MockMultipartFile audio() {
        return new MockMultipartFile("file", "a.ogg", "audio/ogg", new byte[] {1, 2, 3});
    }

    private String coluna(long sessao, String nome) {
        return jdbc.queryForObject("SELECT " + nome + " FROM bot_session WHERE id = ?", String.class, sessao);
    }

    @Test
    void gratisSemSaldoNoMesNaoEntraEProEntra() {
        long ana = usuario(300);
        long semSaldo = pedeRobo(ana);
        assertTrue(bots.claim().isEmpty());
        assertEquals("LIMITE", coluna(semSaldo, "status"));
        assertTrue(coluna(semSaldo, "detail").contains("300 minutos do mês"));

        assinaPro(ana);
        pedeRobo(ana);
        assertEquals(90, bots.claim().orElseThrow().maxMinutes()); // o teto do dia
    }

    @Test
    void semSaldoNoDiaNaoEntra() {
        long ana = usuario(0);
        jdbc.update("UPDATE job SET audio_seconds = 5400 WHERE meeting_id = ?", novaReuniaoNaFila(ana, "a.ogg"));
        long sessao = pedeRobo(ana);
        assertTrue(bots.claim().isEmpty());
        assertTrue(coluna(sessao, "detail").contains("limite diário de 90 minutos"));
    }

    @Test
    void saldoParcialGravaOQueRestaEOAudioUmPoucoMaiorEAceito() {
        long ana = usuario(260);
        long sessao = pedeRobo(ana);
        BotInternalDtos.Claim claim = bots.claim().orElseThrow();
        assertEquals(40, claim.maxMinutes());
        bots.report(sessao, "GRAVANDO", null);
        when(converter.durationSec(any())).thenReturn(40 * 60 + 25); // o gravador fecha alguns segundos depois

        long meetingId = bots.receiveAudio(sessao, audio()).meetingId();

        assertEquals(2425, jdbc.queryForObject("SELECT audio_seconds FROM job WHERE meeting_id = ?", Integer.class, meetingId));
        assertEquals("PROCESSANDO", coluna(sessao, "status"));
        assertTrue(coluna(sessao, "detail").contains("depois de 40 minutos: era o que restava do seu limite do mês"));
        assertTrue(bots.get(ana, sessao).detail().contains("parou de gravar"));
    }

    @Test
    void oRoboEntregaMesmoAcimaDoSaldoMasOUploadComumERecusado() {
        long ana = usuario(0);
        long sessao = pedeRobo(ana);
        bots.claim().orElseThrow();
        jdbc.update("UPDATE job SET audio_seconds = 5400 WHERE meeting_id = ?", novaReuniaoNaFila(ana, "b.ogg"));
        when(converter.durationSec(any())).thenReturn(600);

        assertTrue(bots.receiveAudio(sessao, audio()).meetingId() > 0);
        assertThrows(QuotaExceededException.class, () -> uploads.upload(ana, audio(), "Upload", "geral", "upload"));
    }

    @Test
    void acompanhanteComSaldoAssumeORobo() {
        long ana = usuario(300);
        long bia = novoUsuario("bia@x.com");
        long daAna = pedeRobo(ana);
        long daBia = pedeRobo(bia);

        assertEquals(daBia, bots.claim().orElseThrow().sessionId());
        assertEquals("LIMITE", coluna(daAna, "status"));
        assertEquals("ENTRANDO", coluna(daBia, "status"));
        assertNull(coluna(daBia, "host_session_id"));
    }
}
