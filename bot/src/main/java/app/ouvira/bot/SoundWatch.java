package app.ouvira.bot;

import java.util.OptionalDouble;

/**
 * Confere, durante a gravação, se o som da reunião chega ao gravador. Só mede quando o Meet mostra alguém falando:
 * aí silêncio no gravador quer dizer que o áudio da chamada não está chegando (Chromium tocando em outro lugar,
 * PulseAudio travado), e não que a sala está quieta. Avisa uma vez, depois de {@link #ALERT_AFTER} medições seguidas
 * em silêncio, e guarda os números para o resumo no fim da sessão.
 */
final class SoundWatch {

    static final int ALERT_AFTER = 3;

    private int probes;
    private int silent;
    private int streak;
    private boolean alerted;

    /** Uma medição feita com alguém falando na tela. Verdadeiro na primeira vez que o silêncio seguido passa do limite. */
    boolean record(OptionalDouble maxDb) {
        if (maxDb.isEmpty()) return false;   // não deu para medir: não conta nem para um lado nem para o outro
        probes++;
        if (maxDb.getAsDouble() < AudioRecorder.SILENCE_DB) {
            silent++;
            streak++;
        } else {
            streak = 0;
        }
        if (!alerted && streak >= ALERT_AFTER) {
            alerted = true;
            return true;
        }
        return false;
    }

    int probes() { return probes; }

    int silent() { return silent; }

    boolean alerted() { return alerted; }

    String summary() {
        if (probes == 0) return "nenhuma medição (ninguém apareceu falando na tela)";
        return probes + " medições com alguém falando na tela, " + silent + " em silêncio"
                + (alerted ? " (o som da chamada NÃO chegou ao gravador)" : "");
    }
}
