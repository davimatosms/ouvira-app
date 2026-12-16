package app.ouvira.api.service;

import app.ouvira.api.dto.AskResponse;
import app.ouvira.api.dto.MeetingDetailResponse;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.exception.AskUnavailableException;
import app.ouvira.api.exception.LlmException;
import app.ouvira.api.exception.LlmRateLimitException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Segment;
import app.ouvira.api.model.Speaker;
import app.ouvira.api.model.Task;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.TaskRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * Ferramentas do servidor MCP. Toda leitura passa por {@link MeetingAccess}/consultas que já respeitam a regra:
 * reuniões da própria pessoa e as compartilhadas com as equipes dela. O áudio nunca é exposto.
 */
@Service
public class McpTools {

    /** Resultado de uma ferramenta; {@code error} vira {@code isError} (erro de uso, não do protocolo). */
    public record Result(String text, boolean error) {}

    /** Pedido que o protocolo recusa (ferramenta desconhecida, argumentos inválidos): vira erro JSON-RPC. */
    public static class InvalidParams extends RuntimeException {
        public InvalidParams(String message) { super(message); }
    }

    static final int MAX_LIST = 50;
    static final int MAX_TRANSCRIPT_CHARS = 30_000;
    static final int MAX_SNIPPETS = 20;

    private final MeetingService meetingService;
    private final MeetingAccess access;
    private final MeetingRepository meetings;
    private final SegmentRepository segments;
    private final SpeakerRepository speakers;
    private final TaskRepository tasks;
    private final TaskService taskService;
    private final AskService ask;
    private final ObjectMapper mapper;

    public McpTools(MeetingService meetingService, MeetingAccess access, MeetingRepository meetings,
                    SegmentRepository segments, SpeakerRepository speakers, TaskRepository tasks,
                    TaskService taskService, AskService ask, ObjectMapper mapper) {
        this.meetingService = meetingService;
        this.access = access;
        this.meetings = meetings;
        this.segments = segments;
        this.speakers = speakers;
        this.tasks = tasks;
        this.taskService = taskService;
        this.ask = ask;
        this.mapper = mapper;
    }

    // ---- catálogo ----

    public ArrayNode definitions() {
        ArrayNode list = mapper.createArrayNode();
        list.add(tool("listar_reunioes",
                "Lista as reuniões do Ouvira (as da pessoa e as compartilhadas com as equipes dela), da mais recente para a mais antiga. Não traz a transcrição: use obter_reuniao para o conteúdo.",
                schema(Map.of(
                        "busca", prop("string", "Texto para procurar no título."),
                        "status", prop("string", "Filtra por situação: DONE (prontas), FAILED, QUEUED ou PROCESSING."),
                        "desde", prop("string", "Data inicial (AAAA-MM-DD), inclusive."),
                        "ate", prop("string", "Data final (AAAA-MM-DD), inclusive."),
                        "limite", prop("integer", "Quantas reuniões devolver (1 a 50, padrão 20).")), List.of())));
        list.add(tool("obter_reuniao",
                "Devolve uma reunião: resumo, decisões, tarefas, tópicos, perguntas em aberto e falantes. A transcrição completa só vem com incluir_transcricao=true.",
                schema(Map.of(
                        "reuniao_id", prop("string", "Id da reunião (vem de listar_reunioes)."),
                        "incluir_transcricao", prop("boolean", "Inclui a transcrição por falante (padrão: não).")), List.of("reuniao_id"))));
        list.add(tool("buscar_transcricao",
                "Procura um trecho de texto nas transcrições e devolve as falas que contêm o termo, com reunião, falante e minuto.",
                schema(Map.of(
                        "consulta", prop("string", "Palavra ou frase a procurar."),
                        "reuniao_id", prop("string", "Opcional: limita a busca a uma reunião.")), List.of("consulta"))));
        list.add(tool("perguntar",
                "Faz uma pergunta em linguagem natural sobre as reuniões da pessoa e responde com citações (reunião, minuto e trecho). Usa a cota gratuita de IA do Ouvira: prefira buscar_transcricao ou obter_reuniao quando bastar.",
                schema(Map.of("pergunta", prop("string", "A pergunta, em até 500 caracteres.")), List.of("pergunta"))));
        list.add(tool("listar_tarefas",
                "Lista as tarefas tiradas das reuniões, com responsável e prazo.",
                schema(Map.of(
                        "concluidas", prop("boolean", "true só as concluídas, false só as em aberto; sem o campo, todas."),
                        "reuniao_id", prop("string", "Opcional: só as tarefas de uma reunião.")), List.of())));
        return list;
    }

    // ---- execução ----

    public Result call(long userId, String name, JsonNode args) {
        JsonNode a = args == null || args.isNull() ? mapper.createObjectNode() : args;
        if (!a.isObject()) throw new InvalidParams("Os argumentos precisam ser um objeto.");
        try {
            return switch (name == null ? "" : name) {
                case "listar_reunioes" -> listMeetings(userId, a);
                case "obter_reuniao" -> getMeeting(userId, a);
                case "buscar_transcricao" -> searchTranscript(userId, a);
                case "perguntar" -> ask(userId, a);
                case "listar_tarefas" -> listTasks(userId, a);
                default -> throw new InvalidParams("Ferramenta desconhecida: " + name + ".");
            };
        } catch (NotFoundException e) {
            return new Result(e.getMessage(), true);
        } catch (AskUnavailableException | LlmRateLimitException e) {
            return new Result("A cota gratuita de IA acabou por agora. Tente de novo mais tarde.", true);
        } catch (LlmException e) {
            return new Result("Não foi possível gerar a resposta agora. Tente de novo.", true);
        } catch (IllegalArgumentException e) {
            return new Result(e.getMessage(), true);
        }
    }

    private Result listMeetings(long userId, JsonNode a) {
        String q = text(a, "busca", "");
        String status = text(a, "status", "").trim().toUpperCase(Locale.ROOT);
        OffsetDateTime from = a.hasNonNull("desde") ? day(a.get("desde").asText(), "desde").atStartOfDay().atOffset(ZoneOffset.UTC)
                : OffsetDateTime.of(1970, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime to = a.hasNonNull("ate") ? day(a.get("ate").asText(), "ate").plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC)
                : OffsetDateTime.of(2200, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        int limit = clamp(a.path("limite").asInt(20), 1, MAX_LIST);
        List<Meeting> found = meetings.searchReadable(userId, MeetingRepository.contains(q), status, from, to, PageRequest.of(0, limit));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Meeting m : found) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.getPublicId().toString());
            row.put("titulo", m.getTitle());
            row.put("tipo", m.getType());
            row.put("status", m.getStatus());
            row.put("data", m.getCreatedAt() == null ? null : m.getCreatedAt().toString());
            row.put("duracaoSegundos", m.getDurationS());
            row.put("minha", m.getOwnerId() == userId);
            out.add(row);
        }
        return json(Map.of("total", out.size(), "reunioes", out));
    }

    private Result getMeeting(long userId, JsonNode a) {
        long id = meetingArg(a, "reuniao_id");
        MeetingDetailResponse d = meetingService.get(userId, id); // 404 se não for dela nem de uma equipe dela
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", d.id());
        out.put("titulo", d.title());
        out.put("tipo", d.type());
        out.put("status", d.status());
        out.put("data", d.createdAt() == null ? null : d.createdAt().toString());
        out.put("duracaoSegundos", d.durationSec());
        out.put("minha", d.mine());
        out.put("falantes", d.speakers().stream().map(s -> s.name()).toList());
        out.put("resumo", d.summary());
        out.put("decisoes", d.decisions());
        out.put("tarefas", d.tasks().stream().map(McpTools::taskMap).toList());
        out.put("topicos", d.topics().stream().map(t -> Map.of("titulo", t.title(), "inicioSegundos", t.startSec())).toList());
        out.put("perguntasEmAberto", d.openQuestions());
        if (a.path("incluir_transcricao").asBoolean(false)) {
            Map<String, String> names = d.speakers().stream()
                    .collect(Collectors.toMap(s -> s.label(), s -> s.name(), (x, y) -> x));
            StringBuilder sb = new StringBuilder();
            boolean cut = false;
            for (var seg : d.segments()) {
                String line = "[" + clock(seg.startSec()) + "] " + names.getOrDefault(seg.speaker(), seg.speaker()) + ": " + seg.text() + "\n";
                if (sb.length() + line.length() > MAX_TRANSCRIPT_CHARS) { cut = true; break; }
                sb.append(line);
            }
            out.put("transcricao", sb.toString().strip());
            if (cut) out.put("transcricaoCortada", true);
        }
        return json(out);
    }

    private Result searchTranscript(long userId, JsonNode a) {
        String q = text(a, "consulta", "").strip();
        if (q.length() < 2) return new Result("Informe o texto a procurar (pelo menos 2 caracteres).", true);
        long meetingId = a.hasNonNull("reuniao_id") ? meetingArg(a, "reuniao_id") : 0L;
        if (meetingId != 0) access.readable(userId, meetingId); // 404 fora do acesso
        List<Segment> found = segments.searchReadable(userId, q, meetingId, PageRequest.of(0, MAX_SNIPPETS));
        Set<Long> ids = found.stream().map(Segment::getMeetingId).collect(Collectors.toSet());
        Map<Long, String> titles = new HashMap<>();
        Map<Long, String> publicIds = new HashMap<>();
        meetings.findAllById(ids).forEach(m -> {
            titles.put(m.getId(), m.getTitle());
            publicIds.put(m.getId(), m.getPublicId().toString());
        });
        Map<Long, String> speakerNames = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Speaker s : speakers.findByMeetingIdInOrderByIdAsc(ids)) {
                speakerNames.put(s.getId(), s.getDisplayName() != null && !s.getDisplayName().isBlank() ? s.getDisplayName() : s.getLabel());
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Segment s : found) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("reuniaoId", publicIds.get(s.getMeetingId()));
            row.put("reuniao", titles.get(s.getMeetingId()));
            row.put("falante", speakerNames.get(s.getSpeakerId()));
            row.put("inicioSegundos", s.getStartMs() / 1000);
            row.put("texto", s.getText());
            out.add(row);
        }
        return json(Map.of("total", out.size(), "trechos", out));
    }

    private Result ask(long userId, JsonNode a) {
        String question = text(a, "pergunta", "").strip();
        if (question.isEmpty()) return new Result("Escreva a pergunta.", true);
        if (question.length() > 500) return new Result("A pergunta pode ter no máximo 500 caracteres.", true);
        AskResponse r = ask.ask(userId, question);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("resposta", r.answer());
        out.put("fontes", r.citations().stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("reuniaoId", c.meetingId());
            m.put("reuniao", c.meetingTitle());
            m.put("inicioSegundos", c.startSec());
            m.put("trecho", c.quote());
            return m;
        }).toList());
        return json(out);
    }

    private Result listTasks(long userId, JsonNode a) {
        List<TaskResponse> found;
        if (a.hasNonNull("reuniao_id")) {
            Meeting m = access.readable(userId, meetingArg(a, "reuniao_id"));
            List<Task> list = tasks.findByMeetingIdOrderByIdAsc(m.getId());
            found = list.stream().map(t -> TaskService.toResponse(t, m)).toList();
        } else {
            found = taskService.list(userId, null);
        }
        if (a.hasNonNull("concluidas")) {
            boolean done = a.get("concluidas").asBoolean();
            found = found.stream().filter(t -> t.done() == done).toList();
        }
        List<TaskResponse> limited = found.stream().limit(200).toList();
        return json(Map.of("total", found.size(), "tarefas", limited.stream().map(McpTools::taskMap).toList()));
    }

    // ---- apoio ----

    private static Map<String, Object> taskMap(TaskResponse t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.id() == null ? null : t.id().toString());
        m.put("reuniaoId", t.meetingId() == null ? null : t.meetingId().toString());
        m.put("reuniao", t.meetingTitle());
        m.put("texto", t.text());
        m.put("responsavel", t.owner());
        m.put("prazo", t.due() == null ? null : t.due().toString());
        m.put("concluida", t.done());
        return m;
    }

    private Result json(Object value) {
        try {
            return new Result(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(value), false);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String text(JsonNode a, String field, String def) {
        return a.hasNonNull(field) ? a.get(field).asText() : def;
    }

    /** Id da reunião: o UUID público que listar_reunioes devolve (#161); número ainda aceito na transição. */
    private long meetingArg(JsonNode a, String field) {
        JsonNode n = a.get(field);
        if (n != null && n.isTextual() && n.asText().matches("[0-9a-fA-F-]{36}")) {
            try {
                return meetings.findIdByPublicId(java.util.UUID.fromString(n.asText()))
                        .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
            } catch (IllegalArgumentException e) {
                throw new InvalidParams("O argumento " + field + " precisa ser o id de uma reunião.");
            }
        }
        return requiredLong(a, field);
    }

    private static long requiredLong(JsonNode a, String field) {
        JsonNode n = a.get(field);
        if (n == null || !(n.isIntegralNumber() || (n.isTextual() && n.asText().matches("\\d{1,18}")))) {
            throw new InvalidParams("O argumento " + field + " é obrigatório e precisa ser um número.");
        }
        return n.asLong();
    }

    private static LocalDate day(String s, String field) {
        try {
            return LocalDate.parse(s.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Use o formato AAAA-MM-DD em " + field + ".");
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static String clock(int sec) {
        return String.format("%d:%02d", sec / 60, sec % 60);
    }

    private ObjectNode tool(String name, String description, ObjectNode inputSchema) {
        ObjectNode t = mapper.createObjectNode();
        t.put("name", name);
        t.put("description", description);
        t.set("inputSchema", inputSchema);
        ObjectNode annotations = t.putObject("annotations");
        annotations.put("readOnlyHint", true);
        annotations.put("openWorldHint", false);
        return t;
    }

    private ObjectNode schema(Map<String, ObjectNode> props, List<String> required) {
        ObjectNode s = mapper.createObjectNode();
        s.put("type", "object");
        ObjectNode p = s.putObject("properties");
        // ordem estável: pela ordem de declaração não dá em Map.of, então ordena por nome
        props.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> p.set(e.getKey(), e.getValue()));
        ArrayNode r = s.putArray("required");
        required.forEach(r::add);
        s.put("additionalProperties", false);
        return s;
    }

    private ObjectNode prop(String type, String description) {
        ObjectNode n = mapper.createObjectNode();
        n.put("type", type);
        n.put("description", description);
        return n;
    }
}
