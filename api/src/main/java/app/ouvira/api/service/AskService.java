package app.ouvira.api.service;

import app.ouvira.api.dto.AskLlmAnswer;
import app.ouvira.api.dto.AskResponse;
import app.ouvira.api.exception.AskUnavailableException;
import app.ouvira.api.provider.Embedder;
import app.ouvira.api.provider.LlmClient;
import app.ouvira.api.repository.ChunkRepository;
import app.ouvira.api.repository.ChunkRepository.Hit;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Perguntar (RAG) sobre as reuniões de quem pergunta: busca híbrida filtrada por usuário, resposta da Groq
 * a partir dos trechos e citações montadas aqui (nunca pelo modelo), só com trechos que a busca devolveu.
 */
@Service
public class AskService {

    static final int TOP_K = 6;
    static final int QUOTE_MAX = 240;
    static final String NOT_FOUND = "Não encontrei nada sobre isso nas suas reuniões.";
    /** Um pedido de pergunta: entrada (prompt + trechos) estimada por caracteres / 4, mais a saída. */
    static final int OUTPUT_TOKENS = 600;

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]{3,}");

    private final ChunkRepository chunks;
    private final Embedder embedder;
    private final LlmClient llm;
    private final GroqQuotaService quota;
    private final double maxDayFraction;
    private final String template;
    private final AskHistoryService history;

    public AskService(ChunkRepository chunks, Embedder embedder, LlmClient llm, GroqQuotaService quota,
                      @Value("${ouvira.ask.max-day-fraction:0.8}") double maxDayFraction, AskHistoryService history) {
        this.chunks = chunks;
        this.embedder = embedder;
        this.llm = llm;
        this.quota = quota;
        this.maxDayFraction = maxDayFraction;
        this.template = load("prompts/perguntar.txt");
        this.history = history;
    }

    /** Responde e guarda no histórico de quem perguntou (falha ao guardar não muda a resposta). */
    public AskResponse ask(long userId, String question) {
        AskResponse response = answer(userId, question.strip());
        history.record(userId, question.strip(), response);
        return response;
    }

    private AskResponse answer(long userId, String q) {
        List<Hit> hits = chunks.search(userId, embedder.embed(q), tsQuery(q), TOP_K);
        if (hits.isEmpty()) return new AskResponse(NOT_FOUND, List.of());

        String prompt = prompt(q, hits);
        // as reuniões têm prioridade na cota diária de tokens: perguntar para antes de consumir tudo
        long tokens = prompt.length() / 4 + OUTPUT_TOKENS;
        if (quota.llmDeferUntil(tokens, maxDayFraction).isPresent()) {
            throw new AskUnavailableException("A cota gratuita de IA de hoje acabou. Tente de novo amanhã.");
        }

        AskLlmAnswer result = llm.structured(prompt, AskLlmAnswer.class);
        return new AskResponse(result.answer().strip(), citations(hits, result.sources()));
    }

    String prompt(String question, List<Hit> hits) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hits.size(); i++) {
            Hit h = hits.get(i);
            sb.append('[').append(i + 1).append("] Reunião \"").append(title(h)).append("\" em ")
                    .append(clock(h.startMs() / 1000)).append(":\n").append(h.text()).append("\n\n");
        }
        return template.replace("<<PERGUNTA>>", question).replace("<<TRECHOS>>", sb.toString().strip());
    }

    /** Só números válidos, sem repetir; se o modelo não indicar nenhum, não inventamos citação. */
    static List<AskResponse.Citation> citations(List<Hit> hits, List<Integer> sources) {
        Set<Integer> used = new LinkedHashSet<>();
        if (sources != null) {
            for (Integer n : sources) {
                if (n != null && n >= 1 && n <= hits.size()) used.add(n);
            }
        }
        List<AskResponse.Citation> out = new ArrayList<>();
        for (int n : used) {
            Hit h = hits.get(n - 1);
            String id = h.meetingPublicId() != null ? h.meetingPublicId().toString() : String.valueOf(h.meetingId());
            out.add(new AskResponse.Citation(id, title(h), h.startMs() / 1000, quote(h.text())));
        }
        return out;
    }

    /** Palavras da pergunta unidas por OR, só letras e números (seguro para to_tsquery). */
    static String tsQuery(String question) {
        String t = Normalizer.normalize(question, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        Set<String> words = new LinkedHashSet<>();
        Matcher m = WORD.matcher(t);
        while (m.find() && words.size() < 12) words.add(m.group());
        return String.join(" | ", words);
    }

    private static String title(Hit h) {
        return h.meetingTitle() == null || h.meetingTitle().isBlank() ? "Reunião sem título" : h.meetingTitle();
    }

    private static String quote(String text) {
        String t = text.strip();
        if (t.length() <= QUOTE_MAX) return t;
        int cut = t.lastIndexOf(' ', QUOTE_MAX);
        return t.substring(0, cut > 0 ? cut : QUOTE_MAX).strip() + "…";
    }

    private static String clock(int sec) {
        return String.format("%d:%02d", sec / 60, sec % 60);
    }

    private static String load(String path) {
        try (InputStream in = AskService.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Prompt não encontrado: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
