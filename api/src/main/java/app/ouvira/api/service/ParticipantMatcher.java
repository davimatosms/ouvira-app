package app.ouvira.api.service;

import app.ouvira.api.provider.CalendarProvider.Attendee;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Cruza os nomes que o robô viu na reunião com os convidados do evento da agenda (#317). Só recebe quem
 * esteve na reunião, então na dúvida ninguém recebe:
 * <ul>
 *   <li>o nome visto bate com o nome do convidado na agenda, ou com a parte antes do @ do e-mail
 *       ({@code ana.souza@x.com} vira "ana souza"), ignorando maiúsculas, acentos, espaços extras e o que
 *       estiver entre parênteses no fim ("Ana Souza (Convidado)");</li>
 *   <li>se um nome visto bate com mais de um convidado, nenhum deles recebe por esse nome.</li>
 * </ul>
 */
public final class ParticipantMatcher {

    private ParticipantMatcher() {}

    public static List<Attendee> match(List<String> seenNames, List<Attendee> attendees) {
        Set<Attendee> out = new LinkedHashSet<>();
        for (String seen : seenNames) {
            String key = normalize(seen);
            if (key.isEmpty()) continue;
            List<Attendee> hits = new ArrayList<>();
            for (Attendee a : attendees) {
                if (a.email() == null || a.email().isBlank()) continue;
                if (key.equals(normalize(a.name())) || key.equals(normalize(localPart(a.email())))) hits.add(a);
            }
            if (hits.size() == 1) out.add(hits.get(0));
        }
        return List.copyOf(out);
    }

    static String normalize(String s) {
        if (s == null) return "";
        String t = s.replaceAll("\\s*\\([^)]*\\)\\s*$", "");
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return t.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }

    /** "ana.souza_2@x.com" vira "ana souza": separadores viram espaço e os números saem. */
    static String localPart(String email) {
        int at = email.indexOf('@');
        String local = at < 0 ? email : email.substring(0, at);
        return local.replaceAll("[._\\-+]+", " ").replaceAll("\\d+", " ");
    }
}
