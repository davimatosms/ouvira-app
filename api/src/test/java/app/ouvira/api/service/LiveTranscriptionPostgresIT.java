package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.Job;
import app.ouvira.api.provider.SpeechToText;
import app.ouvira.api.provider.Transcript;
import app.ouvira.api.it.PostgresIT;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Transcrição ao vivo (issue #136) no Postgres real: trechos transcritos durante a gravação, sem repetir no fim,
 * e sem gastar a Groq quando a cota acabou. A transcrição em segundo plano fica desligada; o teste chama direto.
 */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@TestPropertySource(properties = {"ouvira.live.transcribe-enabled=false", "ouvira.live.transcribe-every-ms=30000"})
class LiveTranscriptionPostgresIT extends PostgresIT {

    @Autowired LiveMeetingService live;
    @Autowired LiveTranscriptionService transcription;
    @Autowired JobWorker worker;
    @Autowired GroqQuotaService quota;
    @MockitoBean SpeechToText stt;

    /** O mesmo áudio de exemplo para qualquer janela; o serviço descarta o que passa do tamanho dela. */
    @BeforeEach
    void falso() {
        jdbc.update("DELETE FROM subscription");
        List<Transcript.Segment> segs = List.of(
                new Transcript.Segment(0, 12_000, "um a"),
                new Transcript.Segment(12_000, 30_000, "dois b"),
                new Transcript.Segment(30_000, 48_000, "três c"),
                new Transcript.Segment(48_000, 70_000, "quatro d"));
        when(stt.transcribe(any(), anyString())).thenReturn(new Transcript("pt", "um a dois b três c quatro d", segs));
    }

    @AfterEach
    void limpaAlertas() {
        jdbc.update("DELETE FROM admin_alert WHERE alert_key LIKE 'groq-quota:%'");
    }

    private long novaAoVivo(String email) {
        long id = novoUsuario(email);
        jdbc.update("""
                INSERT INTO subscription (owner_type, owner_id, plan, billing_interval, status, provider)
                VALUES ('USER', ?, 'PRO', 'mensal', 'ativa', 'teste')""", id);
        return id;
    }

    private void trecho(long user, long meeting, int seq, long startMs) {
        live.chunk(user, meeting, new MockMultipartFile("file", "t.webm", "audio/webm", new byte[] {1}), seq, startMs);
    }

    private int semFalante(long meeting) {
        return jdbc.queryForObject("SELECT count(*) FROM segment WHERE meeting_id = ? AND speaker_id IS NULL", Integer.class, meeting);
    }

    private void processa(long meeting) {
        Job job = worker.claim().orElseThrow();
        assertEquals(meeting, job.getMeetingId());
        worker.process(job);
        assertEquals("DONE", jdbc.queryForObject("SELECT status FROM meeting WHERE id = ?", String.class, meeting));
    }

    @Test
    void transcreveDuranteAGravacaoEOStopSoTranscreveOQueSobrou() {
        long ana = novaAoVivo("ana@teste.dev");
        long id = interno(live.start(ana, null).id());
        trecho(ana, id, 0, 0);
        assertEquals(0, transcription.transcribePending(id), "menos de 30 s de áudio ainda");
        trecho(ana, id, 1, 30_000);

        assertEquals(2, transcription.transcribePending(id)); // janela [0, 30 s]
        assertEquals(0, transcription.transcribePending(id), "nada novo");
        assertEquals(30_000, jdbc.queryForObject("SELECT live_transcribed_ms FROM meeting WHERE id = ?", Integer.class, id));

        trecho(ana, id, 2, 60_000);
        assertEquals(0, transcription.transcribePending(id), "no máximo 2 pedidos por minuto");
        jdbc.update("UPDATE meeting SET live_transcribed_at = now() - interval '1 minute' WHERE id = ?", id);
        assertEquals(3, transcription.transcribePending(id)); // janela [28 s, 60 s], sobreposição cortada pelo tempo
        assertEquals(5, semFalante(id));

        var eventos = transcription.segmentsAfter(id, 0);
        assertEquals(5, eventos.size());
        assertEquals(List.of(0, 12_000, 28_000, 40_000, 58_000), eventos.stream().map(e -> e.startMs()).toList());
        assertEquals(3, transcription.segmentsAfter(id, eventos.get(1).id()).size());
        verify(stt, times(2)).transcribe(any(), anyString());

        live.stop(ana, id);
        assertEquals(0, transcription.transcribePending(id), "depois do stop não transcreve mais ao vivo");
        processa(id); // o áudio falso tem 90 s: só a janela [58 s, 90 s] vai para a Groq
        verify(stt, times(3)).transcribe(any(), anyString());
        assertEquals(0, semFalante(id), "o pipeline deu falante a todos os trechos");
        assertTrue(jdbc.queryForObject("SELECT count(*) FROM segment WHERE meeting_id = ?", Integer.class, id) > 0);
    }

    @Test
    void quandoOAoVivoCobriuTudoOStopNaoTranscreveDeNovo() {
        long ana = novaAoVivo("ana@teste.dev");
        long id = interno(live.start(ana, null).id());
        trecho(ana, id, 0, 0);
        trecho(ana, id, 1, 90_000);
        assertTrue(transcription.transcribePending(id) > 0);
        live.stop(ana, id);
        processa(id);
        verify(stt, times(1)).transcribe(any(), anyString());
    }

    @Test
    void semCotaDaGroqAReuniaoSegueGravandoESemPedido() {
        long ana = novaAoVivo("ana@teste.dev");
        HttpHeaders zerou = new HttpHeaders();
        zerou.add("x-ratelimit-remaining-requests", "0");
        quota.recordAudio(0, zerou);
        quota.recordTurboAudio(0, zerou); // os dois modelos sem pedidos
        long id = interno(live.start(ana, null).id());
        trecho(ana, id, 0, 0);
        trecho(ana, id, 1, 30_000);
        assertEquals(0, transcription.transcribePending(id));
        assertEquals(0, semFalante(id));
        verify(stt, never()).transcribe(any(), anyString());
        trecho(ana, id, 2, 35_000); // a gravação continua aceitando trechos
        assertEquals(2, jdbc.queryForObject("SELECT live_last_seq FROM meeting WHERE id = ?", Integer.class, id));
    }

    /** V41: o modelo reserva conta na própria tabela, sem mexer na que a versão anterior da API lê. */
    @Test
    void usoDoTurboContaSeparadoDoPrincipal(@Autowired app.ouvira.api.repository.GroqUsageRepository usage) {
        var janela = java.time.OffsetDateTime.parse("2031-05-01T00:00Z");
        usage.add("STT", "DAY", janela, 100, 1, 0, null, null);
        usage.add("STT_TURBO", "DAY", janela, 40, 1, 0, 99L, null);
        usage.add("STT_TURBO", "DAY", janela, 2, 1, 0, null, null);
        assertEquals(100, usage.find("STT", "DAY", janela).audioSeconds());
        assertEquals(42, usage.find("STT_TURBO", "DAY", janela).audioSeconds());
        assertEquals(2, usage.find("STT_TURBO", "DAY", janela).requests());
    }

    /** A API devolve o id público (#161); o serviço ainda recebe a chave interna. */
    private long interno(java.util.UUID publicId) {
        return jdbc.queryForObject("SELECT id FROM meeting WHERE public_id = ?", Long.class, publicId);
    }
}
