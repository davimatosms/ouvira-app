package app.ouvira.bot;

import java.text.Normalizer;
import java.util.Locale;

/** Comandos que qualquer participante pode digitar no chat da reunião. */
public final class ChatCommands {

    /** Mensagem inteira igual ao comando (o aviso do próprio robô cita o comando, mas no meio de um texto). */
    public static boolean isOptOut(String message) {
        if (message == null) return false;
        String m = Normalizer.normalize(message, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
        return m.equals("/sair-ouvira") || m.equals("/sair ouvira") || m.equals("sair-ouvira") || m.equals("/ouvira sair")
                || m.equals("/ouvira-sair") || m.equals("/opt-out") || m.equals("opt out");
    }

    private ChatCommands() {}
}
