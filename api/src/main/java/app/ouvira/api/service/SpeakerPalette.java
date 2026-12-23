package app.ouvira.api.service;

import app.ouvira.api.dto.SpeakerResponse;
import app.ouvira.api.model.Speaker;
import java.util.ArrayList;
import java.util.List;

/** Cores dos falantes (seção 7 de docs/ouvira.md; iguais a spk-1..6 em web/app/globals.css). Do 7º em diante a sequência se repete. */
public final class SpeakerPalette {

    private static final List<String> COLORS =
            List.of("#0F766E", "#86198F", "#A16207", "#C2410C", "#4D7C0F", "#BE185D");

    private SpeakerPalette() {}

    public static String color(int index) {
        return COLORS.get(index % COLORS.size());
    }

    /**
     * O nome dado pela pessoa (ou visto no Meet), ou null. Rótulo e "Falante N" não são nome: versões antigas da tela
     * gravavam os dois (#508) e o número salvo podia repetir o de outro falante.
     */
    static String realName(String name) {
        if (name == null || name.isBlank()) return null;
        String trimmed = name.trim();
        return trimmed.matches("SPEAKER_\\d+|Falante \\d+") ? null : trimmed;
    }

    /** Falantes de uma reunião, em ordem de criação, já com cor e nome (ou "Falante N"). */
    public static List<SpeakerResponse> toResponses(List<Speaker> speakers) {
        List<SpeakerResponse> out = new ArrayList<>();
        for (int i = 0; i < speakers.size(); i++) {
            Speaker s = speakers.get(i);
            String real = realName(s.getDisplayName());
            String name = real != null ? real : "Falante " + (i + 1);
            out.add(new SpeakerResponse(s.getLabel(), name, color(i)));
        }
        return out;
    }
}
