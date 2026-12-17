package app.ouvira.bot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Fala com a API do Ouvira (rotas /api/internal/bot, autenticadas por X-Bot-Token). Sem estado. */
public class ApiClient implements SessionBackend {

    /** Sessão que o robô deve assumir. */
    public record Claim(long sessionId, String platform, String meetingUrl, String botName, String title, int maxMinutes, int admitTimeoutMinutes) {}

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final String base;
    private final String token;

    public ApiClient(String base, String token) {
        this.base = base;
        this.token = token;
    }

    /** Próxima sessão, ou vazio quando não há nenhuma (204) ou a API está fora do ar. */
    public Optional<Claim> claim() throws IOException, InterruptedException {
        HttpResponse<String> r = send(post("/api/internal/bot/claim").POST(HttpRequest.BodyPublishers.noBody()).build());
        if (r.statusCode() == 204) return Optional.empty();
        ensureOk(r);
        JsonNode n = json.readTree(r.body());
        return Optional.of(new Claim(n.path("sessionId").asLong(), n.path("platform").asText(), n.path("meetingUrl").asText(),
                n.path("botName").asText("Ouvira Notetaker"), n.path("title").asText(""), n.path("maxMinutes").asInt(240),
                n.path("admitTimeoutMinutes").asInt(10)));
    }

    /** Informa o status (também serve de sinal de vida). Devolve {@code stop}: a pessoa tirou o robô. */
    @Override
    public boolean report(long sessionId, String status, String detail) throws IOException, InterruptedException {
        String body = json.writeValueAsString(detail == null ? Map.of("status", status) : Map.of("status", status, "detail", detail));
        HttpResponse<String> r = send(post("/api/internal/bot/sessions/" + sessionId + "/status")
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build());
        ensureOk(r);
        return json.readTree(r.body()).path("stop").asBoolean(false);
    }

    /** Envia o áudio gravado; devolve o id da reunião criada. */
    @Override
    public long uploadAudio(long sessionId, Path audio) throws IOException, InterruptedException {
        String boundary = "----ouvira" + UUID.randomUUID();
        byte[] head = ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + audio.getFileName()
                + "\"\r\nContent-Type: audio/ogg\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] file = Files.readAllBytes(audio);
        byte[] all = new byte[head.length + file.length + tail.length];
        System.arraycopy(head, 0, all, 0, head.length);
        System.arraycopy(file, 0, all, head.length, file.length);
        System.arraycopy(tail, 0, all, head.length + file.length, tail.length);
        HttpResponse<String> r = send(post("/api/internal/bot/sessions/" + sessionId + "/audio")
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .timeout(Duration.ofMinutes(10)).POST(HttpRequest.BodyPublishers.ofByteArray(all)).build());
        ensureOk(r);
        return json.readTree(r.body()).path("meetingId").asLong();
    }

    /** Alguém digitou o comando de saída: a API apaga tudo desta reunião. */
    @Override
    public void optOut(long sessionId) throws IOException, InterruptedException {
        ensureOk(send(post("/api/internal/bot/sessions/" + sessionId + "/opt-out").POST(HttpRequest.BodyPublishers.noBody()).build()));
    }

    /** Quem o robô viu na reunião (#317). A API substitui a lista anterior da sessão e responde 204. */
    @Override
    public void reportParticipants(long sessionId, List<String> names) throws IOException, InterruptedException {
        String body = json.writeValueAsString(Map.of("names", names));
        ensureOk(send(post("/api/internal/bot/sessions/" + sessionId + "/participants")
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build()));
    }

    @Override
    public void reportSpeakers(long sessionId, List<SpeakerTimeline.Turn> turns) throws IOException, InterruptedException {
        List<Map<String, Object>> items = turns.stream()
                .map(t -> Map.<String, Object>of("name", t.name(), "startMs", t.startMs(), "endMs", t.endMs()))
                .toList();
        String body = json.writeValueAsString(Map.of("turns", items));
        ensureOk(send(post("/api/internal/bot/sessions/" + sessionId + "/speakers")
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build()));
    }

    private HttpRequest.Builder post(String path) {
        return HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(30)).header("X-Bot-Token", token);
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static void ensureOk(HttpResponse<String> r) throws IOException {
        if (r.statusCode() / 100 != 2) throw new IOException("A API respondeu HTTP " + r.statusCode() + ": " + r.body());
    }
}
