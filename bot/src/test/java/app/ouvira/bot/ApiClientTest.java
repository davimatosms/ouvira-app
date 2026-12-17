package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** O cliente da API contra um servidor HTTP de mentira (a API de verdade é testada no módulo api/). */
class ApiClientTest {

    HttpServer server;
    ApiClient client;
    final List<String> requests = new ArrayList<>();
    final List<String> bodies = new ArrayList<>();
    final List<String> tokens = new ArrayList<>();
    volatile int claimStatus = 204;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/internal/bot", ex -> {
            requests.add(ex.getRequestMethod() + " " + ex.getRequestURI().getPath());
            tokens.add(ex.getRequestHeaders().getFirst("X-Bot-Token"));
            bodies.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
            String path = ex.getRequestURI().getPath();
            String json = "{}";
            int status = 200;
            if (path.endsWith("/claim")) {
                status = claimStatus;
                json = "{\"sessionId\":9,\"platform\":\"MEET\",\"meetingUrl\":\"https://meet.google.com/abc-defg-hij\",\"botName\":\"Ouvira Notetaker\","
                        + "\"title\":\"Daily\",\"maxMinutes\":90,\"admitTimeoutMinutes\":10}";
            } else if (path.endsWith("/status")) {
                json = "{\"stop\":true}";
            } else if (path.endsWith("/audio")) {
                json = "{\"meetingId\":77}";
            } else if (path.endsWith("/opt-out") || path.endsWith("/participants") || path.endsWith("/speakers")) {
                status = 204;
            }
            byte[] out = status == 204 ? new byte[0] : json.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status, status == 204 ? -1 : out.length);
            if (status != 204) ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
        client = new ApiClient("http://127.0.0.1:" + server.getAddress().getPort(), "segredo");
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void claimSemSessaoDevolveVazio() throws Exception {
        assertEquals(Optional.empty(), client.claim());
        assertEquals("segredo", tokens.get(0), "toda chamada leva o segredo no X-Bot-Token");
    }

    @Test
    void claimComSessaoDevolveOsDados() throws Exception {
        claimStatus = 200;
        ApiClient.Claim c = client.claim().orElseThrow();
        assertEquals(9L, c.sessionId());
        assertEquals("MEET", c.platform());
        assertEquals(90, c.maxMinutes());
        assertEquals("Ouvira Notetaker", c.botName());
    }

    @Test
    void statusDevolveOPedidoDeParada() throws Exception {
        assertTrue(client.report(9, "GRAVANDO", null));
        assertEquals("POST /api/internal/bot/sessions/9/status", requests.get(0));
        assertTrue(bodies.get(0).contains("\"status\":\"GRAVANDO\""));
    }

    @Test
    void enviaOAudioComoMultipartEDevolveAReuniao(@TempDir Path dir) throws Exception {
        Path audio = dir.resolve("sessao-9.ogg");
        Files.write(audio, new byte[] {1, 2, 3, 4});
        assertEquals(77L, client.uploadAudio(9, audio));
        assertTrue(bodies.get(0).contains("name=\"file\"; filename=\"sessao-9.ogg\""));
        assertTrue(bodies.get(0).contains("Content-Type: audio/ogg"));
    }

    @Test
    void optOutChamaARotaDeApagar() throws Exception {
        client.optOut(9);
        assertEquals("POST /api/internal/bot/sessions/9/opt-out", requests.get(0));
    }

    @Test
    void quemFalouVaiComoTrechosEmMilissegundos() throws Exception {
        client.reportSpeakers(9, List.of(new SpeakerTimeline.Turn("Ana Souza", 0, 4200), new SpeakerTimeline.Turn("Bruno", 4300, 9000)));
        assertEquals("POST /api/internal/bot/sessions/9/speakers", requests.get(0));
        assertEquals("segredo", tokens.get(0));
        String body = new String(bodies.get(0).getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
        var turns = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body).path("turns");
        assertEquals(2, turns.size());
        assertEquals("Ana Souza", turns.get(0).path("name").asText());
        assertEquals(0, turns.get(0).path("startMs").asLong());
        assertEquals(4200, turns.get(0).path("endMs").asLong());
        assertEquals("Bruno", turns.get(1).path("name").asText());
    }

    @Test
    void participantesVaoComoListaDeNomes() throws Exception {
        client.reportParticipants(9, List.of("Ana Souza", "João \"Jota\" Lima"));
        assertEquals("POST /api/internal/bot/sessions/9/participants", requests.get(0));
        assertEquals("segredo", tokens.get(0));
        String body = new String(bodies.get(0).getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
        var names = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body).path("names");
        assertEquals(2, names.size());
        assertEquals("Ana Souza", names.get(0).asText());
        assertEquals("João \"Jota\" Lima", names.get(1).asText(), "aspas e acentos chegam intactos");
    }

    @Test
    void erroDaApiViraExcecao() {
        server.removeContext("/api/internal/bot");
        server.createContext("/api/internal/bot", ex -> {
            ex.sendResponseHeaders(401, -1);
            ex.close();
        });
        assertThrows(IOException.class, () -> client.report(9, "GRAVANDO", null));
    }

    @Test
    void configuracaoExigeOSegredo() {
        assertThrows(IllegalStateException.class, () -> BotConfig.fromEnv(java.util.Map.of()));
        BotConfig c = BotConfig.fromEnv(java.util.Map.of("BOT_API_TOKEN", "x", "OUVIRA_API_URL", "http://api:8080/"));
        assertEquals("http://api:8080", c.apiUrl());
        assertEquals(2, c.maxConcurrent());
        assertTrue(c.chatNotice().contains("/sair-ouvira"));
    }
}
