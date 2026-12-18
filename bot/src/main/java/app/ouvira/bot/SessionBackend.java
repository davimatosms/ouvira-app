package app.ouvira.bot;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Para onde a sessão manda o que acontece: a API de verdade ({@link ApiClient}) ou, no modo de ensaio, só o log
 * ({@link TrialBackend}). O {@link BotRunner} só conhece esta interface.
 */
public interface SessionBackend {

    /** Informa o status (também serve de sinal de vida). Devolve {@code true} se a pessoa tirou o robô. */
    boolean report(long sessionId, String status, String detail) throws IOException, InterruptedException;

    /** Entrega o áudio gravado; devolve o id da reunião criada. */
    long uploadAudio(long sessionId, Path audio) throws IOException, InterruptedException;

    /** Alguém pediu para o robô sair e apagar tudo. */
    void optOut(long sessionId) throws IOException, InterruptedException;

    /**
     * Quem o robô viu na reunião (sem ele mesmo), para o e-mail da transcrição aos participantes (#317). A lista
     * substitui a anterior. Sem implementação, não manda nada: sem lista, ninguém recebe o e-mail.
     */
    default void reportParticipants(long sessionId, List<String> names) throws IOException, InterruptedException {}

    /**
     * Quem falou e quando, contado a partir do início da gravação (#443), para a transcrição trazer nomes. A lista
     * substitui a anterior. Sem implementação, não manda nada: a transcrição fica com "Falante 1, 2...".
     */
    default void reportSpeakers(long sessionId, List<SpeakerTimeline.Turn> turns) throws IOException, InterruptedException {}

    /** {@code true} quando o áudio deve ficar na pasta de trabalho depois de "entregue" (modo de ensaio). */
    default boolean keepsAudio() { return false; }
}
