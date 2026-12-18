package app.ouvira.bot;

import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Modo de ensaio ({@code BOT_TRIAL_URL}): nada sai do computador. Cada mudança de fase vai para o log, o áudio
 * fica em {@code BOT_WORK_DIR} e nenhuma chamada de rede é feita para a API do Ouvira.
 */
public class TrialBackend implements SessionBackend {

    private static final Logger log = LoggerFactory.getLogger(TrialBackend.class);

    @Override
    public boolean report(long sessionId, String status, String detail) {
        log.info("Ensaio: fase {}{}", status, detail == null ? "" : " (" + detail + ")");
        return false;   // ninguém do lado da API pede para parar: quem encerra é o tempo do ensaio ou a reunião
    }

    @Override
    public long uploadAudio(long sessionId, Path audio) {
        log.info("Ensaio: áudio guardado em {} (nada foi enviado)", audio);
        return 0;
    }

    @Override
    public void optOut(long sessionId) {
        log.info("Ensaio: alguém digitou o comando de saída; o áudio local foi apagado");
    }

    @Override
    public boolean keepsAudio() { return true; }

    @Override
    public void reportParticipants(long sessionId, java.util.List<String> names) {
        log.info("Ensaio: {} participante(s) vistos: {}", names.size(), names);
    }

    @Override
    public void reportSpeakers(long sessionId, java.util.List<SpeakerTimeline.Turn> turns) {
        log.info("Ensaio: {} trecho(s) de fala lidos na tela: {}", turns.size(), turns);
    }
}
