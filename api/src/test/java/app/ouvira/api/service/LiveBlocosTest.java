package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.GroqUsage;
import app.ouvira.api.provider.AudioConverter;
import app.ouvira.api.provider.AudioStorage;
import app.ouvira.api.provider.SpeechToText;
import app.ouvira.api.provider.Transcript;
import app.ouvira.api.repository.GroqUsageRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Uma hora de reunião ao vivo com a extensão mandando um trecho a cada 5 s: quantos pedidos vão para a Groq e se
 * a fala sai inteira, sem repetir. Serviço de verdade; banco, áudio e fornecedor falsos.
 */
class LiveBlocosTest {

    static final class Relogio extends Clock {
        Instant agora = Instant.parse("2027-01-04T12:00:00Z");

        @Override public Instant instant() { return agora; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    @TempDir Path dir;
    final Relogio relogio = new Relogio();
    final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    final SpeechToText stt = mock(SpeechToText.class);
    final GroqQuotaService quota = mock(GroqQuotaService.class);
    final AudioConverter converter = mock(AudioConverter.class);
    final List<String> gravadas = new ArrayList<>();
    long audioMs;
    long transcritoMs;
    OffsetDateTime transcritoEm;
    long[] janela;
    LiveTranscriptionService ao;

    @BeforeEach
    void setUp() throws Exception {
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any(), any())).thenAnswer(i -> {
            ResultSet rs = mock(ResultSet.class);
            when(rs.getString(1)).thenReturn("LIVE");
            when(rs.getString(2)).thenReturn("a.webm");
            when(rs.getLong(3)).thenReturn(audioMs);
            when(rs.getLong(4)).thenReturn(transcritoMs);
            when(rs.getObject(5, OffsetDateTime.class)).thenReturn(transcritoEm);
            return List.of(i.<RowMapper<Object>>getArgument(1).mapRow(rs, 0));
        });
        when(jdbc.queryForList(anyString(), eq(Long.class), any(), any())).thenReturn(List.of(1L));
        when(jdbc.update(anyString(), any(Object[].class))).thenAnswer(i -> {
            String sql = i.getArgument(0);
            Object[] args = i.getArguments();
            if (sql.startsWith("INSERT INTO segment")) gravadas.add((String) args[4]);
            if (sql.startsWith("UPDATE meeting SET live_transcribed_at")) transcritoEm = (OffsetDateTime) args[1];
            if (sql.startsWith("UPDATE meeting SET live_transcribed_ms")) transcritoMs = (Integer) args[1];
            return 1;
        });
        when(converter.cut(any(), anyLong(), anyLong(), any())).thenAnswer(i -> {
            janela = new long[] {i.getArgument(1), i.getArgument(2)};
            return Files.writeString(dir.resolve("janela.mp3"), "x");
        });
        when(quota.liveAllowed(anyInt())).thenReturn(true);
        AudioStorage storage = mock(AudioStorage.class);
        ao = new LiveTranscriptionService(jdbc, mock(PlatformTransactionManager.class), storage, converter, stt, quota,
                null, relogio, 120_000, false);
    }

    /** Uma "palavra" a cada 5 s do áudio inteiro, devolvida no tempo da janela pedida. */
    private void fornecedorOk() {
        when(stt.transcribe(any(), anyString())).thenAnswer(i -> {
            List<Transcript.Segment> segs = new ArrayList<>();
            for (long t = janela[0] / 5000 * 5000; t < janela[1]; t += 5000) {
                long de = Math.max(t, janela[0]);
                long ate = Math.min(t + 5000, janela[1]);
                if (de < ate) segs.add(new Transcript.Segment(de - janela[0], ate - janela[0], "p" + t / 5000));
            }
            return new Transcript("pt", "x", segs);
        });
    }

    private void umaHora() {
        for (int i = 1; i <= 720; i++) {
            relogio.agora = relogio.agora.plusSeconds(5);
            audioMs = i * 5000L;
            try {
                ao.transcribePending(1);
            } catch (RuntimeException e) {
                // a gravação segue; o serviço real só registra
            }
        }
    }

    @Test
    void umaHoraGasta30PedidosSemPerderNemRepetirFala() {
        fornecedorOk();
        umaHora();

        verify(stt, times(30)).transcribe(any(), anyString());
        assertEquals(3_600_000, transcritoMs);
        List<String> esperado = new ArrayList<>();
        for (int i = 0; i < 720; i++) esperado.add("p" + i);
        assertEquals(esperado, gravadas);
    }

    @Test
    void comAGroqFalhandoTambemNaoPassaDe30PedidosPorHora() {
        when(stt.transcribe(any(), anyString())).thenThrow(new IllegalStateException("groq 500"));
        umaHora();

        verify(stt, atMost(30)).transcribe(any(), anyString());
        assertEquals(0, transcritoMs, "nada se perde: o áudio fica para o fim");
    }

    @Test
    void osPedidosDoDiaReservadosAsGravadasPausamOAoVivo() {
        GroqUsageRepository repo = mock(GroqUsageRepository.class);
        GroqQuotaService real = new GroqQuotaService(repo, null, null, null, relogio, 7200, 28800, 200000, 5, 3000);
        when(repo.find(anyString(), anyString(), any())).thenReturn(new GroqUsage(0, 59, 0, null, null));
        assertTrue(real.liveAllowed(122));
        when(repo.find(anyString(), anyString(), any())).thenReturn(new GroqUsage(0, 60, 0, null, null));
        assertFalse(real.liveAllowed(122), "100 do dia menos 40 reservados");
    }

    @Test
    void naJanelaOTempoDasPalavrasAndaComOTrecho() throws Exception {
        when(converter.cut(any(), org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn(dir);
        org.mockito.Mockito.doReturn(new app.ouvira.api.provider.Transcript("pt", "", List.of(
                new app.ouvira.api.provider.Transcript.Segment(3_000, 4_000, "Oi.",
                        List.of(new app.ouvira.api.provider.Transcript.Word(3_100, 3_500, "Oi.")))))).when(stt).transcribe(any(), any());
        assertEquals(List.of(new app.ouvira.api.provider.Transcript.Word(121_100, 121_500, "Oi.")),
                ao.window(dir, 118_000, 200_000, 120_000).get(0).words());
    }
}
