package app.ouvira.api.service;

import app.ouvira.api.dto.MeetingSummary;
import app.ouvira.api.exception.LlmException;
import app.ouvira.api.provider.LlmClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Resumo, decisões e tarefas de uma reunião. Transcrição curta: uma chamada. Longa: map-reduce
 * (resumo parcial por bloco, depois uma junção final).
 */
@Service
public class SummaryService {

    /** Estimativa de tokens: caracteres / 4. */
    static final int SINGLE_CALL_MAX_TOKENS = 3_000; // cabe nos 8K TPM do gpt-oss-120b grátis (entrada + prompt + raciocínio + saída)
    static final int BLOCK_TOKENS = 2_500;
    static final int CHARS_PER_TOKEN = 4;
    static final int MAX_DECISIONS = 8;
    static final int MAX_TOPICS = 12;
    static final int MAX_OPEN_QUESTIONS = 8;

    static final Set<String> TYPES = Set.of("geral", "daily", "1:1", "entrevista", "aula", "cliente");

    private final LlmClient llm;
    private final ObjectMapper mapper;
    private final Map<String, String> templates = new ConcurrentHashMap<>();

    public SummaryService(LlmClient llm, ObjectMapper mapper) {
        this.llm = llm;
        this.mapper = mapper;
    }

    public String modelName() {
        return llm.modelName();
    }

    public MeetingSummary summarize(List<Aligner.Turn> turns, String meetingType, LocalDate meetingDate) {
        String type = normalizeType(meetingType);
        List<String> lines = lines(turns);
        int totalChars = lines.stream().mapToInt(l -> l.length() + 1).sum();

        if (totalChars <= SINGLE_CALL_MAX_TOKENS * CHARS_PER_TOKEN) {
            return clean(llm.structured(mapPrompt(type, String.join("\n", lines), 1, 1, meetingDate), MeetingSummary.class));
        }

        List<String> blocks = blocks(lines, BLOCK_TOKENS * CHARS_PER_TOKEN);
        List<MeetingSummary> partials = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            partials.add(llm.structured(mapPrompt(type, blocks.get(i), i + 1, blocks.size(), meetingDate), MeetingSummary.class));
        }
        return clean(llm.structured(reducePrompt(type, partials, meetingDate), MeetingSummary.class));
    }

    // ---- prompts ----

    /** Data da reunião para o prompt: "2026-12-13 (domingo)". */
    static String dateLine(LocalDate date) {
        String dia = date.getDayOfWeek().getDisplayName(TextStyle.FULL, new Locale("pt", "BR"));
        return date + " (" + dia + ")";
    }

    private String dateBlock(LocalDate meetingDate) {
        return "DATA DA REUNIÃO: " + dateLine(meetingDate) + "\n" + template("datas") + "\n" + calendar(meetingDate) + "\n\n";
    }

    private static final List<String> WEEKS = List.of("esta semana", "semana que vem", "daqui a duas semanas");

    /** O modelo erra a conta de "sexta-feira" (#502): damos a data de cada um dos próximos 14 dias para ele copiar. */
    static String calendar(LocalDate meetingDate) {
        // semana de segunda a domingo; 14 dias sempre alcançam o domingo da semana que vem
        LocalDate monday = meetingDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return meetingDate.plusDays(1).datesUntil(meetingDate.plusDays(15))
                .map(d -> dateLine(d) + " [" + WEEKS.get((int) ChronoUnit.WEEKS.between(monday, d)) + "]")
                .collect(Collectors.joining("\n", "CALENDÁRIO dos próximos dias:\n", ""));
    }

    String mapPrompt(String type, String text, int part, int total, LocalDate meetingDate) {
        StringBuilder sb = new StringBuilder(template("tipo-" + fileKey(type)))
                .append("\n\n").append(dateBlock(meetingDate)).append(template("regras")).append("\n").append(template("formato")).append("\n");
        if (total > 1) {
            sb.append("A transcrição abaixo é a parte ").append(part).append(" de ").append(total)
                    .append(" da reunião. Resuma apenas esta parte.\n\n");
        }
        return sb.append("TRANSCRIÇÃO:\n").append(text).toString();
    }

    String reducePrompt(String type, List<MeetingSummary> partials, LocalDate meetingDate) {
        String json;
        try {
            json = mapper.writeValueAsString(partials);
        } catch (JsonProcessingException e) {
            throw new LlmException("Não foi possível montar o resumo final.", e);
        }
        return template("reduce") + "\nESTILO DO RESUMO:\n" + template("tipo-" + fileKey(type)) + "\n"
                + dateBlock(meetingDate) + template("regras") + "\n" + template("formato") + "\nRESUMOS PARCIAIS:\n" + json;
    }

    private String template(String name) {
        return templates.computeIfAbsent(name, n -> {
            try (InputStream in = SummaryService.class.getResourceAsStream("/prompts/" + n + ".txt")) {
                if (in == null) throw new IllegalStateException("Modelo de prompt ausente: " + n);
                return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
            } catch (IOException e) {
                throw new IllegalStateException("Não foi possível ler o modelo de prompt " + n, e);
            }
        });
    }

    static String normalizeType(String type) {
        return type != null && TYPES.contains(type) ? type : "geral";
    }

    private static String fileKey(String type) {
        return type.replace(':', '-');
    }

    // ---- divisão ----

    /**
     * Uma linha por trecho: "[mm:ss] Falante N: texto". Falantes numerados pela ordem em que aparecem. Com o nome do
     * Meet (#443), "Falante N (Nome)": o número continua para o sentimento por falante, e o nome vai para as tarefas.
     */
    static List<String> lines(List<Aligner.Turn> turns) {
        Map<String, String> names = new LinkedHashMap<>();
        List<String> out = new ArrayList<>();
        for (Aligner.Turn t : turns) {
            String name = names.computeIfAbsent(t.speakerId(), k -> {
                String real = MeetSpeakers.nameOf(k);
                return "Falante " + (names.size() + 1) + (real == null ? "" : " (" + real + ")");
            });
            long sec = t.startMs() / 1000;
            out.add(String.format(Locale.ROOT, "[%02d:%02d] %s: %s", sec / 60, sec % 60, name, t.text()));
        }
        return out;
    }

    /** Junta linhas inteiras em blocos de até maxChars; uma linha maior que isso é cortada nos espaços. */
    static List<String> blocks(List<String> lines, int maxChars) {
        List<String> blocks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : lines) {
            for (String piece : split(line, maxChars)) {
                if (current.length() > 0 && current.length() + piece.length() + 1 > maxChars) {
                    blocks.add(current.toString());
                    current.setLength(0);
                }
                if (current.length() > 0) current.append('\n');
                current.append(piece);
            }
        }
        if (current.length() > 0) blocks.add(current.toString());
        return blocks;
    }

    private static List<String> split(String line, int maxChars) {
        if (line.length() <= maxChars) return List.of(line);
        List<String> pieces = new ArrayList<>();
        String rest = line;
        while (rest.length() > maxChars) {
            int cut = rest.lastIndexOf(' ', maxChars);
            if (cut <= 0) cut = maxChars;
            pieces.add(rest.substring(0, cut));
            rest = rest.substring(cut).stripLeading();
        }
        if (!rest.isEmpty()) pieces.add(rest);
        return pieces;
    }

    // ---- limpeza ----

    /** Tira duplicatas (decisões e tarefas) e respeita o máximo de decisões. */
    static MeetingSummary clean(MeetingSummary s) {
        Set<String> seenDecisions = new LinkedHashSet<>();
        List<String> decisions = new ArrayList<>();
        for (String d : s.decisions()) {
            if (seenDecisions.add(key(d)) && decisions.size() < MAX_DECISIONS) decisions.add(d.trim());
        }
        Set<String> seenTasks = new LinkedHashSet<>();
        List<MeetingSummary.Task> tasks = new ArrayList<>();
        for (MeetingSummary.Task t : s.tasks()) {
            if (seenTasks.add(key(t.text()))) tasks.add(t);
        }
        Set<String> seenQuestions = new LinkedHashSet<>();
        List<String> questions = new ArrayList<>();
        for (String q : s.openQuestions()) {
            if (q != null && !q.isBlank() && seenQuestions.add(key(q)) && questions.size() < MAX_OPEN_QUESTIONS) {
                questions.add(q.trim());
            }
        }
        return new MeetingSummary(s.summaryMd().trim(), decisions, tasks, cleanTopics(s.topics()), questions, s.sentiment());
    }

    /** Descarta tópicos sem título ou início, corrige fim antes do início, ordena pelo início e limita. */
    static List<MeetingSummary.Topic> cleanTopics(List<MeetingSummary.Topic> topics) {
        List<MeetingSummary.Topic> out = new ArrayList<>();
        for (MeetingSummary.Topic t : topics) {
            if (t == null || t.title() == null || t.title().isBlank() || t.startSec() == null) continue;
            int start = Math.max(0, t.startSec());
            int end = t.endSec() == null ? start : Math.max(start, t.endSec());
            out.add(new MeetingSummary.Topic(t.title().trim(), start, end));
        }
        out.sort(Comparator.comparingInt(MeetingSummary.Topic::startSec));
        return out.size() > MAX_TOPICS ? new ArrayList<>(out.subList(0, MAX_TOPICS)) : out;
    }

    private static String key(String text) {
        String n = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }
}
