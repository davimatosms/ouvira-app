package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.dto.LiveMeetingResponse;
import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.InvalidUploadException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.exception.PaymentRequiredException;
import app.ouvira.api.service.LiveMeetingService;
import java.nio.file.Files;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

/** Reunião ao vivo (issue #135): trechos emendados em ordem e, no stop, um job normal com o arquivo inteiro. */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class LiveMeetingPostgresIT extends PostgresIT {

    @Autowired LiveMeetingService live;

    /** subscription não tem FK para app_user, então o TRUNCATE do PostgresIT não a limpa. */
    @BeforeEach
    void limpaAssinaturas() {
        jdbc.update("DELETE FROM subscription");
    }

    private long assinantePro(String email) {
        long id = novoUsuario(email);
        jdbc.update("""
                INSERT INTO subscription (owner_type, owner_id, plan, billing_interval, status, provider)
                VALUES ('USER', ?, 'PRO', 'mensal', 'ativa', 'teste')""", id);
        return id;
    }

    private static MockMultipartFile trecho(String texto) {
        return new MockMultipartFile("file", "t.webm", "audio/webm", texto.getBytes());
    }

    /** A API devolve o id público (#161); o serviço ainda recebe a chave interna. */
    private long interno(java.util.UUID publicId) {
        return jdbc.queryForObject("SELECT id FROM meeting WHERE public_id = ?", Long.class, publicId);
    }

    private Map<String, Object> reuniao(long id) {
        return jdbc.queryForMap("SELECT status, live_started_at, live_audio_key, live_last_seq, source FROM meeting WHERE id = ?", id);
    }

    @Test
    void trechosEmOrdemViramUmArquivoEOStopEnfileiraUmJobNormal() throws Exception {
        long ana = assinantePro("ana@teste.dev");
        LiveMeetingResponse r = live.start(ana, "Daily ao vivo");
        long id = interno(r.id());
        assertEquals("LIVE", r.status());
        assertEquals(0, r.nextSeq());
        Map<String, Object> m = reuniao(id);
        assertEquals("LIVE", m.get("status"));
        assertEquals("extension", m.get("source"));
        assertNotNull(m.get("live_started_at"));
        String key = (String) m.get("live_audio_key");

        assertEquals(1, live.chunk(ana, id, trecho("aaa"), 0, 0).nextSeq());
        assertEquals(2, live.chunk(ana, id, trecho("bbb"), 1, 5000).nextSeq());
        // reenvio de trecho já recebido é ignorado
        assertEquals(2, live.chunk(ana, id, trecho("bbb"), 1, 5000).nextSeq());
        // pulou um trecho: 409 e nada muda
        assertThrows(ConflictException.class, () -> live.chunk(ana, id, trecho("ddd"), 3, 15000));
        assertEquals(3, live.chunk(ana, id, trecho("ccc"), 2, 10000).nextSeq());

        assertEquals("aaabbbccc", Files.readString(AUDIO_DIR.resolve(key)));
        assertEquals(2, reuniao(id).get("live_last_seq"));

        QueueResponse q = live.stop(ana, id);
        assertEquals(r.id(), q.id());
        assertEquals("QUEUED", q.status());
        assertEquals("QUEUED", reuniao(id).get("status"));
        assertNull(reuniao(id).get("live_audio_key"));
        assertEquals(key, jdbc.queryForObject("SELECT audio_path FROM job WHERE meeting_id = ?", String.class, id));

        // depois do stop não aceita mais trechos nem um segundo stop
        assertThrows(ConflictException.class, () -> live.chunk(ana, id, trecho("eee"), 3, 15000));
        assertThrows(ConflictException.class, () -> live.stop(ana, id));
    }

    @Test
    void tipoEscolhidoFicaNaReuniaoAoVivoESemTipoVaiGeral() {
        long ana = assinantePro("ana@teste.dev");
        long venda = interno(live.start(ana, "Venda", "Cliente").id());
        long semTipo = interno(live.start(ana, null, "  ").id());

        assertEquals("cliente", jdbc.queryForObject("SELECT type FROM meeting WHERE id = ?", String.class, venda));
        assertEquals("geral", jdbc.queryForObject("SELECT type FROM meeting WHERE id = ?", String.class, semTipo));
    }

    @Test
    void tipoInvalidoNaoAbreReuniao() {
        long ana = assinantePro("ana@teste.dev");
        var e = assertThrows(app.ouvira.api.exception.InvalidUploadException.class, () -> live.start(ana, null, "festa"));
        assertEquals("Tipo de reunião inválido.", e.getMessage());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM meeting", Integer.class));
    }

    @Test
    void semPlanoPagoDa402() {
        long bia = novoUsuario("bia@teste.dev");
        assertThrows(PaymentRequiredException.class, () -> live.start(bia, null));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM meeting", Integer.class));
    }

    @Test
    void outraPessoaNaoMexeNaReuniao() {
        long ana = assinantePro("ana@teste.dev");
        long caio = assinantePro("caio@teste.dev");
        long id = interno(live.start(ana, null).id());
        assertThrows(NotFoundException.class, () -> live.chunk(caio, id, trecho("x"), 0, 0));
        assertThrows(NotFoundException.class, () -> live.stop(caio, id));
        assertEquals("Reunião ao vivo", jdbc.queryForObject("SELECT title FROM meeting WHERE id = ?", String.class, id));
    }

    @Test
    void reuniaoQueNaoEstaAoVivoDa409() {
        long ana = assinantePro("ana@teste.dev");
        long normal = novaReuniaoNaFila(ana, "x.mp3");
        assertThrows(ConflictException.class, () -> live.chunk(ana, normal, trecho("x"), 0, 0));
        assertThrows(ConflictException.class, () -> live.stop(ana, normal));
    }

    @Test
    void stopSemNenhumTrechoDa409EContinuaAoVivo() {
        long ana = assinantePro("ana@teste.dev");
        long id = interno(live.start(ana, null).id());
        assertThrows(ConflictException.class, () -> live.stop(ana, id));
        assertEquals("LIVE", reuniao(id).get("status"));
    }

    @Test
    void trechoVazioOuNumeroInvalidoDa400() {
        long ana = assinantePro("ana@teste.dev");
        long id = interno(live.start(ana, null).id());
        assertThrows(InvalidUploadException.class,
                () -> live.chunk(ana, id, new MockMultipartFile("file", "t.webm", "audio/webm", new byte[0]), 0, 0));
        assertThrows(InvalidUploadException.class, () -> live.chunk(ana, id, trecho("x"), -1, 0));
    }

    @Test
    void pingNaPausaAdiaOFechamentoPorAbandono() {
        long ana = assinantePro("ana@teste.dev");
        long id = interno(live.start(ana, null).id());
        live.chunk(ana, id, trecho("aaa"), 0, 0);
        // pausada há 20 min: sem o ping, seria fechada como abandonada
        jdbc.update("UPDATE meeting SET live_last_chunk_at = now() - interval '20 minutes' WHERE id = ?", id);
        assertEquals(1, live.ping(ana, id).nextSeq());
        assertEquals(0, live.closeAbandoned(15));
        assertEquals("LIVE", reuniao(id).get("status"));
        // ao retomar, o próximo trecho entra normalmente
        assertEquals(2, live.chunk(ana, id, trecho("bbb"), 1, 5000).nextSeq());
        assertThrows(NotFoundException.class, () -> live.ping(novoUsuario("caio@teste.dev"), id));
    }

    @Test
    void descartarApagaAReuniaoParcialEOAudio() throws Exception {
        long ana = assinantePro("ana@teste.dev");
        long id = interno(live.start(ana, null).id());
        live.chunk(ana, id, trecho("aaa"), 0, 0);
        String key = (String) reuniao(id).get("live_audio_key");
        assertThrows(NotFoundException.class, () -> live.discard(novoUsuario("caio@teste.dev"), id));
        live.discard(ana, id);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM meeting WHERE id = ?", Integer.class, id));
        assertFalse(Files.exists(AUDIO_DIR.resolve(key)));
        // reunião que já saiu de LIVE não é descartada por aqui
        long normal = novaReuniaoNaFila(ana, "x.mp3");
        assertThrows(ConflictException.class, () -> live.discard(ana, normal));
    }
}
