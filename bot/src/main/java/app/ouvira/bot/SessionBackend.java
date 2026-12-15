package app.ouvira.bot;

import java.io.IOException;
import java.nio.file.Path;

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

    /** {@code true} quando o áudio deve ficar na pasta de trabalho depois de "entregue" (modo de ensaio). */
    default boolean keepsAudio() { return false; }
}
