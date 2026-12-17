package app.ouvira.bot.platform;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Transforma o texto dos itens do painel de pessoas em nomes: a primeira linha de cada item, sem sufixos como
 * "(You)" ou "(Presenting)", sem o próprio robô e sem repetir. A API recebe até {@link #MAX_NAMES} nomes de até
 * {@link #MAX_LENGTH} caracteres.
 */
public final class Participants {

    public static final int MAX_NAMES = 300;
    public static final int MAX_LENGTH = 200;
    private static final Pattern TRAILING_PARENS = Pattern.compile("(\\s*\\([^()]*\\))+\\s*$");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private Participants() {}

    /** Nomes limpos, na ordem em que apareceram, sem o robô ({@code botName}). */
    public static List<String> names(List<String> rawItems, String botName) {
        String bot = key(botName);
        Set<String> seen = new LinkedHashSet<>();
        List<String> out = new ArrayList<>();
        for (String raw : rawItems) {
            String name = clean(raw);
            if (name.isEmpty() || key(name).equals(bot) || !seen.add(key(name))) continue;
            out.add(name);
            if (out.size() == MAX_NAMES) break;
        }
        return out;
    }

    /** Primeira linha não vazia, sem os parênteses do fim, com espaços normalizados e cortada no limite. */
    static String clean(String raw) {
        if (raw == null) return "";
        String first = raw.lines().map(String::strip).filter(l -> !l.isEmpty()).findFirst().orElse("");
        String name = SPACES.matcher(TRAILING_PARENS.matcher(first).replaceAll("")).replaceAll(" ").strip();
        return name.length() > MAX_LENGTH ? name.substring(0, MAX_LENGTH).strip() : name;
    }

    private static String key(String name) {
        return name == null ? "" : clean(name).toLowerCase(Locale.ROOT);
    }
}
