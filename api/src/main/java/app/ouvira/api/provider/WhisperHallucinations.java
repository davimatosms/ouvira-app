package app.ouvira.api.provider;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Frases que o Whisper inventa em trechos de silêncio ou ruído. Ele foi treinado com vídeos legendados, então no
 * silêncio às vezes "transcreve" o crédito da legenda ("Legenda por Sônia Ruberti", "Legendas pela comunidade
 * Amara.org") ou o fim de um vídeo ("Obrigado por assistir"). Nada disso é fala da reunião.
 */
public final class WhisperHallucinations {

    /** Probabilidade de "não há fala" acima disto, com baixa confiança no texto, é silêncio (o critério do próprio Whisper). */
    static final double NO_SPEECH = 0.6;
    static final double LOW_LOGPROB = -1.0;

    /** Créditos de legenda: valem em qualquer trecho, porque ninguém fala isso numa reunião. */
    private static final Pattern CREDITS = Pattern.compile(
            "^(legenda|legendas|legendado|legendagem|traducao|transcricao|revisao)( e (legendas?|traducao|revisao))?"
                    + "( (por|pela|pelo|de|da|do)\\b| ?:).*"
                    + "|.*\\bamara ?\\.? ?org\\b.*"
                    + "|.*\\b(subtitles|captions) by\\b.*");

    /** Fins de vídeo: só quando são o trecho inteiro, porque uma frase assim pode aparecer no meio de uma fala real. */
    private static final Set<String> VIDEO_ENDINGS = Set.of(
            "obrigado por assistir", "obrigada por assistir", "obrigado por assistirem", "obrigada por assistirem",
            "obrigado por assistir ate aqui", "obrigada por assistir ate aqui",
            "inscreva se no canal", "se inscreva no canal", "nao esqueca de se inscrever no canal",
            "deixe seu like", "ate o proximo video", "ate o proximo video tchau",
            "thanks for watching", "thank you for watching");

    private WhisperHallucinations() {}

    /** O trecho é invenção do Whisper e deve sair da transcrição? Os números do Whisper podem faltar (nulos). */
    public static boolean isHallucination(String text, Double noSpeechProb, Double avgLogprob) {
        if (text == null || text.isBlank()) return true;
        String n = normalize(text);
        if (n.isEmpty()) return true;
        if (CREDITS.matcher(n).matches()) return true;
        if (VIDEO_ENDINGS.contains(n)) return true;
        if (n.contains("transcricao de uma reuniao em portugues do brasil")) return true;   // eco do prompt
        return noSpeechProb != null && avgLogprob != null && noSpeechProb > NO_SPEECH && avgLogprob < LOW_LOGPROB;
    }

    /** Minúsculas, sem acentos, sem pontuação nas pontas e com espaços simples ("Legenda: Sônia!" -> "legenda: sonia"). */
    static String normalize(String text) {
        String s = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        s = s.replaceAll("[\\-–—_]", " ").replaceAll("[!?¡¿\"“”'‘’()\\[\\]…]", " ");
        s = s.replaceAll("\\s+", " ").trim();
        return s.replaceAll("^[.,;: ]+|[.,;: ]+$", "").trim();
    }
}
