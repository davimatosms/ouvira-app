package app.ouvira.bot;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Comandos que qualquer participante pode digitar no chat da reunião. */
public final class ChatCommands {

    /** Comandos com barra: valem sozinhos ou no começo da mensagem ("/sair-ouvira por favor"). */
    private static final List<String> SLASH = List.of("/sair-ouvira", "/sair ouvira", "/ouvira sair", "/ouvira-sair", "/opt-out");
    /** Sem barra: só valem como a mensagem inteira, para não pegar uma frase comum que comece igual. */
    private static final List<String> PLAIN = List.of("sair-ouvira", "opt out");
    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[.!?;,]+$");

    /**
     * O participante pediu para o robô sair? A mensagem precisa começar com o comando (o aviso do próprio robô cita
     * o comando, mas no meio de um texto). Ignora maiúsculas, acentos, espaços extras e pontuação no fim.
     */
    public static boolean isOptOut(String message) {
        if (message == null) return false;
        String m = Normalizer.normalize(message, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
        m = TRAILING_PUNCTUATION.matcher(m).replaceAll("").trim();
        if (PLAIN.contains(m)) return true;
        for (String command : SLASH) {
            if (m.equals(command)) return true;
            if (m.startsWith(command) && isSeparator(m.charAt(command.length()))) return true;
        }
        return false;
    }

    private static boolean isSeparator(char c) {
        return c == ' ' || c == '.' || c == ',' || c == '!' || c == '?' || c == ';' || c == ':';
    }

    private ChatCommands() {}
}
