package app.ouvira.api.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Coach de fala: métricas por falante a partir da transcrição com tempos, sem LLM.
 * Classe pura (sem Spring nem banco), para ser testada com transcrições de exemplo.
 */
public final class SpeechCoach {

    /** Mudar as regras abaixo exige subir este número: invalida o cache da tabela {@code coach_report}. */
    public static final int VERSION = 1;

    /** Pausa maior que isso encerra o monólogo mesmo sem outro falante no meio. */
    static final int MONOLOGUE_GAP_MS = 3000;
    /** Um turno que começa antes do fim do anterior, ou com menos que isso de intervalo, é interrupção. */
    static final int INTERRUPTION_GAP_MS = 300;

    public record Turn(String speaker, int startMs, int endMs, String text) {}

    public record Filler(String term, int count) {}

    /** Métricas de um falante (por rótulo). Sem nomes nem cores: isso é da camada de apresentação. */
    public record SpeakerStats(String speaker, double talkSeconds, int words, double wordsPerMinute,
                               List<Filler> fillers, int fillerTotal, double fillersPerMinute,
                               double longestMonologueSec, int interruptionsMade, int interruptionsReceived) {}

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+(?:[-'’][\\p{L}\\p{N}]+)*");
    private static final String B = "(?<![\\p{L}\\p{N}])";   // início de palavra (funciona com acentos)
    private static final String E = "(?![\\p{L}\\p{N}])";    // fim de palavra
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    /** Termo, regex e filtro de falsos positivos (recebe o texto em minúsculas e a posição do achado). */
    private record Rule(String term, Pattern pattern, Context filter) {}

    @FunctionalInterface
    private interface Context {
        boolean counts(String text, int start, int end);
    }

    private static final String PUNCT_BEFORE = "(?:^|[.,;:!?…\\-—–(\"])\\s*$";
    private static final Pattern CLAUSE_START = Pattern.compile(PUNCT_BEFORE);
    private static final Pattern DET_BEFORE_TIPO = Pattern.compile(
            "(?:^|\\s)(?:um|uma|o|a|os|as|de|do|da|no|na|por|que|qual|quais|cada|esse|essa|este|esta|aquele|aquela|"
                    + "desse|deste|nesse|neste|outro|outra|mesmo|mesma|novo|nova|seu|sua|meu|minha|nosso|nossa|"
                    + "algum|nenhum|qualquer|todo|tal|qu[ãa]o)\\s+$");
    private static final Pattern DE_AFTER_TIPO = Pattern.compile("^\\s+(?:de|da|do|das|dos)(?![\\p{L}])");
    private static final Pattern TEMPO_BEFORE_ENTAO = Pattern.compile("(?:^|\\s)(?:at[ée]|desde|s[óo])\\s+$");
    private static final Pattern NEG_BEFORE_SABE = Pattern.compile(
            "(?:^|\\s)(?:n[ãa]o|j[áa]|quem|ele|ela|voc[êe]|vc|que|se|nem|eu|a gente|gente|tu|vcs|vocês)\\s+$");
    private static final Pattern GREETING_AFTER_AI = Pattern.compile(
            "^\\s*[,!?]?\\s*(?:tudo|pessoal|galera|gente|cara|beleza|como|tranquilo|joia|jóia|blz)\\b.*", Pattern.DOTALL);
    private static final Pattern NOT_FILLER_AFTER_ASSIM = Pattern.compile(
            "^\\s*(?:como|que|por diante|mesmo|tamb[ée]m|sendo|sim|s[óo]|seria|ficou)\\b.*", Pattern.DOTALL);

    private static final List<Rule> RULES = List.of(
            rule("né", B + "né" + E, null),
            // "tipo" substantivo ("um tipo de", "que tipo", "esse tipo") não conta; "tipo assim", "tipo, enfim" sim.
            rule("tipo", B + "tipo" + E, (t, s, e) ->
                    !DET_BEFORE_TIPO.matcher(t.substring(0, s)).find()
                            && !DE_AFTER_TIPO.matcher(t.substring(e)).find()),
            // "até então", "desde então" e "só então" são tempo, não muleta.
            rule("então", B + "então" + E, (t, s, e) -> !TEMPO_BEFORE_ENTAO.matcher(t.substring(0, s)).find()),
            // "aí" só no começo da frase ("aí a gente...", "e aí") e fora de cumprimento ("e aí, tudo bem?").
            rule("aí", B + "aí" + E, (t, s, e) -> {
                String before = t.substring(0, s).replaceAll("\\s+(?:e|então|mas|daí)\\s*$", " ");
                return CLAUSE_START.matcher(before).find() && !GREETING_AFTER_AI.matcher(t.substring(e)).matches();
            }),
            // "assim" no começo da frase ou depois de "tipo"; "assim como", "assim que", "é assim" não contam.
            rule("assim", B + "assim" + E, (t, s, e) -> {
                String before = t.substring(0, s);
                boolean start = CLAUSE_START.matcher(before).find() || before.matches("(?s).*(?:^|\\s)tipo\\s+$");
                return start && !NOT_FILLER_AFTER_ASSIM.matcher(t.substring(e)).matches();
            }),
            rule("na verdade", B + "na\\s+verdade" + E, null),
            rule("basicamente", B + "basicamente" + E, null),
            rule("enfim", B + "enfim" + E, null),
            // "sabe" como pergunta-muleta ("..., sabe?", "sabe"), não "ele sabe", "você sabe a resposta".
            rule("sabe", B + "sabe" + E, (t, s, e) ->
                    t.substring(e).matches("(?s)^\\s*(?:[?,.!…]|$).*")
                            && !NEG_BEFORE_SABE.matcher(t.substring(0, s)).find()),
            // Hesitações alongadas: ééé, eee, hã, ahn, hum, hmm.
            rule("ééé/hã", B + "(?:é{2,}h?|e{3,}h?|éh+m*|hã+|ãh+|ahn+|hum+|hm{2,}|ãn+)" + E, null));

    private static Rule rule(String term, String regex, Context filter) {
        return new Rule(term, Pattern.compile(regex, FLAGS), filter);
    }

    private SpeechCoach() {}

    public static List<SpeakerStats> analyze(List<Turn> segments) {
        List<Turn> sorted = segments.stream()
                .filter(t -> t.speaker() != null && t.text() != null)
                .sorted(Comparator.comparingInt(Turn::startMs))
                .toList();

        Map<String, double[]> talk = new LinkedHashMap<>();          // [segundos falados]
        Map<String, Integer> words = new LinkedHashMap<>();
        Map<String, Map<String, Integer>> fillers = new LinkedHashMap<>();
        for (Turn t : sorted) {
            talk.computeIfAbsent(t.speaker(), k -> new double[1])[0] += Math.max(0, t.endMs() - t.startMs()) / 1000.0;
            words.merge(t.speaker(), countWords(t.text()), Integer::sum);
            Map<String, Integer> f = fillers.computeIfAbsent(t.speaker(), k -> new LinkedHashMap<>());
            countFillers(t.text()).forEach((term, n) -> f.merge(term, n, Integer::sum));
        }

        List<Turn> turns = mergeIntoTurns(sorted);
        Map<String, Double> longest = new LinkedHashMap<>();
        Map<String, Integer> made = new LinkedHashMap<>();
        Map<String, Integer> received = new LinkedHashMap<>();
        for (int i = 0; i < turns.size(); i++) {
            Turn cur = turns.get(i);
            longest.merge(cur.speaker(), (cur.endMs() - cur.startMs()) / 1000.0, Math::max);
            if (i == 0) continue;
            Turn prev = turns.get(i - 1);
            if (!prev.speaker().equals(cur.speaker()) && cur.startMs() < prev.endMs() + INTERRUPTION_GAP_MS) {
                made.merge(cur.speaker(), 1, Integer::sum);
                received.merge(prev.speaker(), 1, Integer::sum);
            }
        }

        List<SpeakerStats> out = new ArrayList<>();
        for (String speaker : talk.keySet()) {
            double sec = talk.get(speaker)[0];
            double min = sec / 60.0;
            int w = words.getOrDefault(speaker, 0);
            List<Filler> list = fillers.get(speaker).entrySet().stream()
                    .map(e -> new Filler(e.getKey(), e.getValue()))
                    .sorted(Comparator.comparingInt(Filler::count).reversed())
                    .toList();
            int total = list.stream().mapToInt(Filler::count).sum();
            out.add(new SpeakerStats(speaker, round1(sec), w, min > 0 ? round1(w / min) : 0, list, total,
                    min > 0 ? round1(total / min) : 0, round1(longest.getOrDefault(speaker, 0.0)),
                    made.getOrDefault(speaker, 0), received.getOrDefault(speaker, 0)));
        }
        return out;
    }

    /** Segmentos seguidos do mesmo falante (pausa até 3 s) viram um turno; é o turno que vale para monólogo e interrupção. */
    static List<Turn> mergeIntoTurns(List<Turn> sorted) {
        List<Turn> turns = new ArrayList<>();
        for (Turn t : sorted) {
            Turn last = turns.isEmpty() ? null : turns.get(turns.size() - 1);
            if (last != null && last.speaker().equals(t.speaker()) && t.startMs() - last.endMs() <= MONOLOGUE_GAP_MS) {
                turns.set(turns.size() - 1, new Turn(last.speaker(), last.startMs(), Math.max(last.endMs(), t.endMs()), ""));
            } else {
                turns.add(new Turn(t.speaker(), t.startMs(), t.endMs(), ""));
            }
        }
        return turns;
    }

    static int countWords(String text) {
        Matcher m = WORD.matcher(text);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    /** Vícios de linguagem do texto, por termo (só os que aparecem). */
    static Map<String, Integer> countFillers(String raw) {
        String text = Normalizer.normalize(raw, Normalizer.Form.NFC).toLowerCase(Locale.forLanguageTag("pt-BR"));
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Rule r : RULES) {
            Matcher m = r.pattern().matcher(text);
            int n = 0;
            while (m.find()) {
                if (r.filter() == null || r.filter().counts(text, m.start(), m.end())) n++;
            }
            if (n > 0) out.put(r.term(), n);
        }
        return out;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
