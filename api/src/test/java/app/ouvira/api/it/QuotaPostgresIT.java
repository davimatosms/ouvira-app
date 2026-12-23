package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import app.ouvira.api.exception.QuotaExceededException;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.service.BotService;
import app.ouvira.api.service.MeetingService;
import app.ouvira.api.service.UploadService;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Limites do plano no envio (#523) com o banco de verdade: simultâneos, reunião apagada, fila do mês e robô. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@TestPropertySource(properties = "ouvira.limits.daily-minutes-per-user=90")
class QuotaPostgresIT extends PostgresIT {

    @Autowired UploadService uploads;
    @Autowired MeetingService meetings;
    @Autowired BotService bots;
    @MockitoBean AudioConverter converter;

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

    private void envia(long userId, int minutos) {
        when(converter.durationSec(any())).thenReturn(minutos * 60);
        uploads.upload(userId, new MockMultipartFile("file", "a.ogg", "audio/ogg", new byte[] {1, 2, 3}), "A", "geral", "upload");
    }

    private long reunioes() {
        return jdbc.queryForObject("SELECT count(*) FROM meeting", Long.class);
    }

    @Test
    void enviosSimultaneosNaoPassamDoLimiteDoDia() throws Exception {
        long ana = usuario(0);
        when(converter.durationSec(any())).thenReturn(50 * 60);
        var pool = Executors.newFixedThreadPool(4);
        try {
            var largada = new CountDownLatch(1);
            List<Future<Boolean>> envios = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                envios.add(pool.submit(() -> {
                    largada.await();
                    try {
                        uploads.upload(ana, new MockMultipartFile("file", "a.ogg", "audio/ogg", new byte[] {1}), "A", "geral", "upload");
                        return true;
                    } catch (QuotaExceededException e) {
                        return false;
                    }
                }));
            }
            largada.countDown();
            int aceitos = 0;
            for (Future<Boolean> e : envios) if (e.get()) aceitos++;
            assertEquals(1, aceitos);
            assertEquals(1, reunioes());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void apagarAReuniaoNaoDevolveOsMinutosDoDiaMasAQueFalhouDevolve() {
        long ana = usuario(0);
        envia(ana, 80);
        long id = jdbc.queryForObject("SELECT id FROM meeting", Long.class);
        meetings.delete(ana, id);
        assertThrows(QuotaExceededException.class, () -> envia(ana, 20));

        envia(ana, 10);
        long falhou = jdbc.queryForObject("SELECT id FROM meeting", Long.class);
        jdbc.update("UPDATE meeting SET status = 'FAILED' WHERE id = ?", falhou);
        meetings.delete(ana, falhou);
        envia(ana, 10);

        jdbc.update("DELETE FROM app_user WHERE id = ?", ana);
        assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM deleted_usage", Long.class));
    }

    @Test
    void limiteDoMesContaAFilaEOArquivo() {
        long ana = usuario(250);
        assertThrows(QuotaExceededException.class, () -> envia(ana, 51));
        envia(ana, 30);
        QuotaExceededException e = assertThrows(QuotaExceededException.class, () -> envia(ana, 21));
        assertTrue(e.getMessage().contains("300"), e.getMessage());
        envia(ana, 20);
        assertEquals(2, reunioes());
    }

    @Test
    void roboGravandoReservaNoEnvioESessaoMortaNao() {
        long ana = usuario(0);
        bots.join(ana, "https://meet.google.com/abc-defg-hij", null);
        bots.claim().orElseThrow(); // sem fim conhecido: reserva 60 min
        assertThrows(QuotaExceededException.class, () -> envia(ana, 40));
        jdbc.update("UPDATE bot_session SET updated_at = now() - interval '10 minutes'");
        envia(ana, 40);
    }
}
