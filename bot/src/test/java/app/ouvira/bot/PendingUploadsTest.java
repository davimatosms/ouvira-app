package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Reenvio do áudio pendente, com API falsa e pasta temporária. */
class PendingUploadsTest {

    @TempDir
    Path dir;

    private final FakeApi api = new FakeApi();

    private Path file(String name) throws IOException {
        return Files.writeString(dir.resolve(name), "ogg");
    }

    @Test
    void enviaOPendenteEApagaOArquivoLocal() throws Exception {
        Path pendente = file("pendente-sessao-7.ogg");

        assertEquals(new PendingUploads.Result(1, 0, 0), new PendingUploads(dir, api).retry());

        assertEquals(List.of(7L), api.sent);
        assertFalse(Files.exists(pendente));
    }

    @Test
    void comAApiForaOArquivoFicaParaDepois() throws Exception {
        Path pendente = file("pendente-sessao-7.ogg");
        api.errors.put(7L, new IOException("Connection refused"));

        assertEquals(new PendingUploads.Result(0, 1, 0), new PendingUploads(dir, api).retry());

        assertTrue(Files.exists(pendente));
        api.errors.clear();
        assertEquals(new PendingUploads.Result(1, 0, 0), new PendingUploads(dir, api).retry(), "a próxima rodada envia");
        assertFalse(Files.exists(pendente));
    }

    @Test
    void sessaoQueNaoAceitaMaisAudioNaoETentadaDeNovo() throws Exception {
        Path pendente = file("pendente-sessao-7.ogg");
        api.errors.put(7L, new IOException("A API respondeu HTTP 409: {\"erro\":\"Esta sessão não aceita áudio.\"}"));

        assertEquals(new PendingUploads.Result(0, 0, 1), new PendingUploads(dir, api).retry());

        assertFalse(Files.exists(pendente));
        assertTrue(Files.exists(dir.resolve("recusado-sessao-7.ogg")), "o arquivo fica guardado, com outro nome");
        assertEquals(new PendingUploads.Result(0, 0, 0), new PendingUploads(dir, api).retry());
        assertEquals(1, api.attempts);
    }

    @Test
    void apiOcupadaOuLentaNaoContaComoRecusa() {
        assertFalse(PendingUploads.refusedByApi(new IOException("A API respondeu HTTP 429: devagar")));
        assertFalse(PendingUploads.refusedByApi(new IOException("A API respondeu HTTP 408: ")));
        assertFalse(PendingUploads.refusedByApi(new IOException("A API respondeu HTTP 503: ")));
        assertFalse(PendingUploads.refusedByApi(new IOException((String) null)));
        assertTrue(PendingUploads.refusedByApi(new IOException("A API respondeu HTTP 404: ")));
    }

    @Test
    void umErroNaoImpedeOsOutros() throws Exception {
        file("pendente-sessao-1.ogg");
        file("pendente-sessao-2.ogg");
        api.errors.put(1L, new IOException("timeout"));

        assertEquals(new PendingUploads.Result(1, 1, 0), new PendingUploads(dir, api).retry());

        assertEquals(List.of(2L), api.sent);
    }

    @Test
    void naoMexeEmArquivosComOutroNome() throws Exception {
        List<Path> outros = List.of(file("sessao-3-entrou-100.png"), file("pendente-sessao-x.ogg"),
                file("recusado-sessao-4.ogg"), file("pendente-sessao-5.wav"));

        assertEquals(new PendingUploads.Result(0, 0, 0), new PendingUploads(dir, api).retry());

        assertEquals(0, api.attempts);
        for (Path f : outros) assertTrue(Files.exists(f), f.toString());
    }

    @Test
    void pastaQueNaoExisteNaoLanca() {
        assertEquals(new PendingUploads.Result(0, 0, 0), new PendingUploads(dir.resolve("nada"), api).retry());
    }

    private static final class FakeApi implements SessionBackend {
        final List<Long> sent = new ArrayList<>();
        final Map<Long, IOException> errors = new HashMap<>();
        int attempts;

        @Override
        public boolean report(long sessionId, String status, String detail) {
            return false;
        }

        @Override
        public long uploadAudio(long sessionId, Path audio) throws IOException {
            attempts++;
            IOException e = errors.get(sessionId);
            if (e != null) throw e;
            sent.add(sessionId);
            return 100 + sessionId;
        }

        @Override
        public void optOut(long sessionId) {}
    }
}
