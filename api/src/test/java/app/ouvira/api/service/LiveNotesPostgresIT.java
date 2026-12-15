package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.dto.LiveViewResponse;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.it.PostgresIT;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;

/**
 * Notas ao vivo, parte 3 (issue #139) no Postgres real: notas com IA a partir da transcrição ao vivo, o estado da
 * tela (GET /live) e a limpeza de reunião abandonada. Os serviços em segundo plano ficam desligados; o teste chama direto.
 */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
@TestPropertySource(properties = {"ouvira.live.transcribe-enabled=false", "ouvira.live.cleanup-enabled=false"})
class LiveNotesPostgresIT extends PostgresIT {

    @Autowired LiveMeetingService live;
    @Autowired LiveNotesService notes;
    @Autowired GroqQuotaService quota;
    @Autowired app.ouvira.api.provider.AudioStorage storage;

    @BeforeEach
    void limpa() {
        jdbc.update("DELETE FROM subscription");
    }

    @AfterEach
    void limpaAlertas() {
        jdbc.update("DELETE FROM admin_alert WHERE alert_key LIKE 'groq-quota:%'");
    }

    private long pro(String email) {
        long id = novoUsuario(email);
        jdbc.update("""
                INSERT INTO subscription (owner_type, owner_id, plan, billing_interval, status, provider)
                VALUES ('USER', ?, 'PRO', 'mensal', 'ativa', 'teste')""", id);
        return id;
    }

    private void trecho(long user, long meeting, int seq) {
        live.chunk(user, meeting, new MockMultipartFile("file", "t.webm", "audio/webm", new byte[] {1}), seq, seq * 10_000L);
    }

    /** Simula 5 minutos já transcritos ao vivo, com dois trechos sem falante. */
    private void transcrito(long meeting) {
        jdbc.update("INSERT INTO segment (meeting_id, start_ms, end_ms, text) VALUES (?, 0, 150000, 'vamos manter o lançamento')", meeting);
        jdbc.update("INSERT INTO segment (meeting_id, start_ms, end_ms, text) VALUES (?, 150000, 300000, 'documentação até sexta')", meeting);
        jdbc.update("UPDATE meeting SET live_transcribed_ms = 300000 WHERE id = ?", meeting);
    }

    private String status(long meeting) {
        return jdbc.queryForObject("SELECT status FROM meeting WHERE id = ?", String.class, meeting);
    }

    private void parado(long meeting) {
        jdbc.update("UPDATE meeting SET live_last_chunk_at = now() - interval '20 minutes' WHERE id = ?", meeting);
    }

    @Test
    void notasSaemComCincoMinutosDeFalaENaoRepetemLogoDepois() {
        long ana = pro("ana@teste.dev");
        long id = interno(live.start(ana, null).id());
        trecho(ana, id, 0);
        assertFalse(notes.maybeUpdate(id), "sem 5 min transcritos ainda não há notas");
        transcrito(id);

        assertTrue(notes.maybeUpdate(id));
        assertFalse(notes.maybeUpdate(id), "no máximo uma vez a cada 5 min");

        LiveViewResponse view = live.view(ana, id);
        assertTrue(view.notesMd().contains("Lançamento"));
        assertNotNull(view.notesUpdatedAt());
        assertEquals(2, view.segments().size());
        assertEquals(1, view.nextSeq());
        assertEquals(300_000, view.transcribedMs());
    }

    @Test
    void semCotaDeTokensAsNotasEsperamOResumoDoFim() {
        long ana = pro("ana@teste.dev");
        long id = interno(live.start(ana, null).id());
        trecho(ana, id, 0);
        transcrito(id);
        HttpHeaders zerado = new HttpHeaders();
        zerado.add("x-ratelimit-remaining-requests", "0");
        quota.recordTokens(0, zerado);

        assertFalse(notes.maybeUpdate(id));
        assertNull(notes.current(id));
    }

    @Test
    void verAoVivoSoDaDonaEDaReuniaoAoVivo() {
        long ana = pro("ana@teste.dev");
        long bia = pro("bia@teste.dev");
        long id = interno(live.start(ana, null).id());
        assertThrows(NotFoundException.class, () -> live.view(bia, id));
        assertNull(live.view(ana, id).notesMd());
        trecho(ana, id, 0);
        live.stop(ana, id);
        assertThrows(ConflictException.class, () -> live.view(ana, id));
    }

    @Test
    void reuniaoAbandonadaComAudioEntraNaFilaESemAudioEApagada() throws Exception {
        long ana = pro("ana@teste.dev");
        long comAudio = interno(live.start(ana, null).id());
        trecho(ana, comAudio, 0);
        trecho(ana, comAudio, 1);
        long semAudio = interno(live.start(ana, null).id());
        Path vazio = storage.resolve(jdbc.queryForObject("SELECT live_audio_key FROM meeting WHERE id = ?", String.class, semAudio));
        long ativa = interno(live.start(ana, null).id());
        trecho(ana, ativa, 0);
        parado(comAudio);
        parado(semAudio);

        assertEquals(2, live.closeAbandoned(15));

        assertEquals("QUEUED", status(comAudio));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM job WHERE meeting_id = ?", Integer.class, comAudio));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM meeting WHERE id = ?", Integer.class, semAudio));
        assertFalse(Files.exists(vazio));
        assertEquals("LIVE", status(ativa), "reunião com trecho recente continua ao vivo");
        assertEquals(0, live.closeAbandoned(15));
    }

    @Test
    void abandonadaAcimaDaCotaDoDiaFicaComFalhaEAudioParaReprocessar() {
        long ana = pro("ana@teste.dev");
        long cheia = novaReuniaoNaFila(ana, "outra.mp3");
        jdbc.update("UPDATE job SET audio_seconds = 7200 WHERE meeting_id = ?", cheia);
        long id = interno(live.start(ana, null).id());
        trecho(ana, id, 0);
        parado(id);

        assertEquals(1, live.closeAbandoned(15));

        assertEquals("FAILED", status(id));
        assertEquals("QUOTA_EXCEEDED", jdbc.queryForObject("SELECT error_code FROM meeting WHERE id = ?", String.class, id));
        String audio = jdbc.queryForObject("SELECT audio_path FROM job WHERE meeting_id = ?", String.class, id);
        assertTrue(Files.exists(storage.resolve(audio)), "o áudio fica guardado para reprocessar");
        assertEquals("FAILED", jdbc.queryForObject("SELECT status FROM job WHERE meeting_id = ?", String.class, id));
    }

    /** A API devolve o id público (#161); o serviço ainda recebe a chave interna. */
    private long interno(java.util.UUID publicId) {
        return jdbc.queryForObject("SELECT id FROM meeting WHERE public_id = ?", Long.class, publicId);
    }
}
