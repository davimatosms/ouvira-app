package app.ouvira.bot;

import java.time.Duration;
import java.time.Instant;

/**
 * Máquina de estados de uma sessão do robô, sem nenhum acesso ao navegador (por isso dá para testar).
 * O {@link BotRunner} traduz o que vê na página em {@link Signal}s e executa o {@link Step} devolvido.
 *
 * <pre>
 * JOINING --lobby--> WAITING --admitido--> RECORDING --(todos saíram | fim | tempo máximo)--> FINISHED(UPLOAD)
 *    RECORDING: removido da chamada --> FINISHED(DISCARD): igual ao /sair-ouvira, nada é guardado (#349)
 *    |                  |                      |
 *    +-----------(recusado | tempo de admissão esgotado)--> FINISHED(NOT_ADMITTED)
 *    qualquer fase: /sair-ouvira --> FINISHED(OPT_OUT)    pessoa tirou o robô --> FINISHED(DISCARD)    erro --> FINISHED(FAILED|UPLOAD)
 *    RECORDING: gravador falhou --> FINISHED(UPLOAD do que já foi gravado, se houver)
 *    RECORDING: ninguém além do robô contado na chamada por NOBODY_CAME --> FINISHED(DISCARD), nada é enviado
 *    RECORDING: fora da chamada (tela não reconhecida, de espera ou de recusa) por OUT_OF_CALL_GRACE --> FINISHED(UPLOAD), como o fim da reunião
 *    qualquer fase: o navegador caiu --> FINISHED(UPLOAD gravando | FAILED antes), na hora
 *    qualquer fase: robô desligando (deploy, reinício) --> FINISHED(UPLOAD gravando | FAILED antes)
 * </pre>
 */
public final class SessionMachine {

    public enum Phase { JOINING, WAITING, RECORDING, FINISHED }

    /** O que aconteceu na reunião. */
    public enum Signal { IN_LOBBY, ADMITTED, DENIED, REMOVED, MEETING_ENDED, OPT_OUT_COMMAND, STOP_REQUESTED, ERROR, RECORDER_FAILED, SHUTDOWN,
        INVALID_LINK, SIGN_IN_REQUIRED,
        /** O Meet pediu login e a conta Google do robô está sem login ou com o login vencido (#405). */
        ACCOUNT_SIGNED_OUT,
        /** A tela não mostra a chamada nem um estado conhecido (sem botão de sair): provável tela de fim que o robô não reconhece. */
        OUT_OF_CALL,
        /** A aba do navegador fechou ou travou: não há mais reunião para ver nem para ouvir (#394). */
        BROWSER_GONE }

    /**
     * Gravando, quanto tempo a tela pode ficar fora da chamada sem estado reconhecido antes de o robô encerrar como fim
     * de reunião. Sem isso, uma tela de fim com texto novo deixaria o robô gravando silêncio até o tempo máximo.
     */
    public static final Duration OUT_OF_CALL_GRACE = Duration.ofMinutes(2);
    /** Só para o log e o screenshot: a pessoa não vê, porque para ela é um fim de reunião normal. */
    public static final String OUT_OF_CALL_DETAIL = "A tela ficou fora da chamada sem um estado reconhecido; encerrei como fim da reunião.";

    /** O que a pessoa lê quando o ffmpeg não inicia ou para no meio da reunião. */
    /** Falhas de entrada com motivo reconhecido na tela: dizem à pessoa o que fazer. */
    public static final String INVALID_LINK_DETAIL = "O link da reunião é inválido ou expirou. Confira o convite e agende de novo.";
    public static final String SIGN_IN_REQUIRED_DETAIL = "A reunião só aceita pessoas com login na organização. "
            + "Peça ao anfitrião para permitir convidados ou use a extensão nesta reunião.";
    public static final String ACCOUNT_SIGNED_OUT_DETAIL = "O robô está sem login na conta Google dele, e o Meet não deixa ele "
            + "entrar assim. Use a extensão nesta reunião enquanto o login do robô é refeito.";

    /** O navegador do robô caiu (#394). */
    public static final String BROWSER_GONE_RECORDING_DETAIL = "O navegador do robô fechou no meio da reunião; enviei o áudio "
            + "gravado até ali. O que veio depois não foi gravado.";
    public static final String BROWSER_GONE_BEFORE_DETAIL = "O navegador do robô fechou antes de entrar na reunião. "
            + "Use a extensão nesta reunião.";

    public static final String RECORDER_FAILED_DETAIL = "O gravador de áudio do robô falhou. Use a extensão nesta reunião.";

    /** O processo do robô foi parado (deploy, reinício da máquina) com a sessão em andamento. */
    public static final String SHUTDOWN_RECORDING_DETAIL = "O robô foi reiniciado no meio da reunião; enviei o áudio gravado até ali.";
    /**
     * O tempo de admissão acabou sem o robô ter chegado nem à sala de espera (a tela ficou num estado que ele não
     * reconhece): não é culpa do anfitrião, então não vira "ninguém admitiu".
     */
    public static final String NO_LOBBY_DETAIL = "O robô não conseguiu chegar à sala de espera desta reunião. Use a extensão nesta reunião.";
    /**
     * Com o robô no convite ele entra direto, sem ninguém admitir (#466). Se a contagem mostra zero pessoas por este
     * tempo e ninguém apareceu, a reunião não aconteceu (ou mudou de link): ele sai sem gravar silêncio até o tempo máximo.
     */
    public static final Duration NOBODY_CAME = Duration.ofMinutes(15);
    public static final String NOBODY_CAME_DETAIL = "Ninguém entrou na reunião nos primeiros 15 minutos, então o Ouvira saiu. "
            + "Nada foi gravado.";
    public static final String SHUTDOWN_BEFORE_DETAIL = "O robô foi reiniciado antes de ser admitido na reunião. Use a extensão nesta reunião.";

    /** Como a sessão termina: o que fazer com o áudio. */
    public enum Outcome {
        /** Sobe o áudio e o pipeline normal roda. */
        UPLOAD,
        /** Ninguém admitiu o robô: não há áudio. */
        NOT_ADMITTED,
        /** A pessoa parou o robô pelo app ou o removeu da chamada: descarta o que gravou. */
        DISCARD,
        /** Alguém digitou o comando de saída: descarta e manda a API apagar tudo. */
        OPT_OUT,
        /** Falhou antes de gravar. */
        FAILED
    }

    /**
     * Resultado de um evento. {@code report}: status a informar à API (null = nada a informar).
     * {@code outcome}: não nulo quando a sessão terminou.
     */
    public record Step(Phase phase, String report, Outcome outcome, String detail) {
        static final Step NONE = new Step(null, null, null, null);

        public boolean changed() { return phase != null; }
        public boolean finished() { return outcome != null; }
    }

    private final Duration maxDuration;
    private final Duration admitTimeout;
    private final Duration aloneGrace;
    /** Contagem ilegível por este tempo, depois que alguém já esteve na chamada, conta como sala vazia. */
    static final Duration UNKNOWN_AS_ALONE = Duration.ofMinutes(3);
    private final Instant startedAt;

    private Phase phase = Phase.JOINING;
    private Instant recordingSince;
    private Instant aloneSince;
    /** Alguém além do robô já esteve na chamada. Antes disso, sala vazia é só a reunião que ainda não começou. */
    private boolean sawOthers;
    /** Desde quando a contagem está ilegível (-1), depois que alguém já esteve na chamada. */
    private Instant unknownSince;
    /** Desde quando a contagem mostra zero pessoas sem ninguém ter aparecido ainda; zera com contagem ilegível. */
    private Instant nobodySince;
    private Instant outOfCallSince;
    /** Quando a chamada ficou sem ninguém para ouvir, se a sessão acabou por isso (sala vazia ou fora da chamada). */
    private Instant emptySince;
    /** A sala vazia de agora começou pela contagem ilegível (e não por contar zero pessoas). */
    private boolean aloneFromUnknown;
    /** Qual regra encerrou a sessão, em palavras, só para o log. */
    private String exitRule;

    public SessionMachine(Instant startedAt, Duration maxDuration, Duration admitTimeout, Duration aloneGrace) {
        this.startedAt = startedAt;
        this.maxDuration = maxDuration;
        this.admitTimeout = admitTimeout;
        this.aloneGrace = aloneGrace;
    }

    public Phase phase() { return phase; }

    /**
     * O instante em que a chamada ficou vazia para o robô, quando a sessão acabou por isso: a última pessoa saiu, ou a
     * tela ficou fora da chamada. Tudo o que foi gravado depois disso é espera em silêncio e pode ser cortado do áudio.
     * Nulo nos outros finais (fim da reunião pelo anfitrião, tempo máximo, pedido de parar).
     */
    public Instant emptySince() { return emptySince; }

    /**
     * Qual regra encerrou a sessão (sozinho, contagem ilegível, fora da chamada, tempo máximo, sinal da tela...),
     * para o log dizer por que o robô saiu. Nulo enquanto a sessão não terminou.
     */
    public String exitRule() { return exitRule; }

    public Step on(Signal signal, Instant now) {
        if (phase == Phase.FINISHED) return Step.NONE;
        Step step = react(signal, now);
        if (step.finished() && exitRule == null) exitRule = "sinal " + signal;
        return step;
    }

    private Step react(Signal signal, Instant now) {
        return switch (signal) {
            case IN_LOBBY -> switch (phase) {
                case JOINING -> move(Phase.WAITING, "SALA_DE_ESPERA", null, null);
                case RECORDING -> outOfCall(now);   // mandado de volta à espera, ou tela de fim parecida: sem botão de sair
                default -> Step.NONE;
            };
            case ADMITTED -> phase == Phase.RECORDING ? backInCall() : admitted(now);
            case OUT_OF_CALL -> phase == Phase.RECORDING ? outOfCall(now) : Step.NONE;
            case DENIED -> phase == Phase.RECORDING ? outOfCall(now) : notAdmitted("O anfitrião recusou a entrada do Ouvira Notetaker.");
            case REMOVED -> phase == Phase.RECORDING
                    ? finish("REMOVIDO", Outcome.DISCARD, "O Ouvira foi removido da chamada. Nada desta reunião foi guardado.")
                    : notAdmitted("O Ouvira foi removido da chamada antes de entrar.");
            case MEETING_ENDED -> phase == Phase.RECORDING
                    ? finish(null, Outcome.UPLOAD, null)
                    : finish("ERRO", Outcome.FAILED, "A reunião terminou antes de o Ouvira entrar.");
            case OPT_OUT_COMMAND -> finish("OPT_OUT", Outcome.OPT_OUT, "Um participante pediu para o Ouvira sair.");
            case STOP_REQUESTED -> finish(null, Outcome.DISCARD, null);
            case ERROR -> phase == Phase.RECORDING
                    ? finish("ERRO", Outcome.UPLOAD, "O robô teve um problema e saiu; usei o áudio gravado até ali.")
                    : finish("ERRO", Outcome.FAILED, "O robô não conseguiu entrar nesta reunião.");
            case INVALID_LINK -> phase == Phase.RECORDING ? Step.NONE : finish("ERRO", Outcome.FAILED, INVALID_LINK_DETAIL);
            case SIGN_IN_REQUIRED -> phase == Phase.RECORDING ? Step.NONE : finish("ERRO", Outcome.FAILED, SIGN_IN_REQUIRED_DETAIL);
            case ACCOUNT_SIGNED_OUT -> phase == Phase.RECORDING ? Step.NONE : finish("ERRO", Outcome.FAILED, ACCOUNT_SIGNED_OUT_DETAIL);
            case RECORDER_FAILED -> phase == Phase.RECORDING
                    ? finish("ERRO", Outcome.UPLOAD, RECORDER_FAILED_DETAIL)
                    : Step.NONE;
            case BROWSER_GONE -> phase == Phase.RECORDING
                    ? finish("ERRO", Outcome.UPLOAD, BROWSER_GONE_RECORDING_DETAIL)
                    : finish("ERRO", Outcome.FAILED, BROWSER_GONE_BEFORE_DETAIL);
            case SHUTDOWN -> phase == Phase.RECORDING
                    ? finish("ERRO", Outcome.UPLOAD, SHUTDOWN_RECORDING_DETAIL)
                    : finish("ERRO", Outcome.FAILED, SHUTDOWN_BEFORE_DETAIL);
        };
    }

    /**
     * Relógio da sessão. {@code others}: pessoas na chamada além do robô, ou -1 se não deu para contar
     * (nesse caso o robô não sai por "ficou sozinho").
     */
    /**
     * O painel de pessoas mostrou alguém além do robô agora. Vale como contagem positiva: a sala vazia passa a valer
     * e os relógios de "sozinho" e "não sei contar" recomeçam. Como o painel é lido a cada minuto, uma contagem
     * quebrada nunca chega a UNKNOWN_AS_ALONE enquanto ainda há gente na chamada.
     */
    public void othersSeen() {
        if (phase != Phase.RECORDING) return;
        sawOthers = true;
        aloneSince = null;
        unknownSince = null;
        nobodySince = null;
    }

    public Step tick(Instant now, int others) {
        switch (phase) {
            case FINISHED:
                return Step.NONE;
            case JOINING:
            case WAITING:
                if (Duration.between(startedAt, now).compareTo(admitTimeout) >= 0) {
                    exitRule = (phase == Phase.JOINING ? "não chegou à sala de espera em " : "ninguém admitiu em ")
                            + admitTimeout.toSeconds() + " s";
                    if (phase == Phase.JOINING) return finish("ERRO", Outcome.FAILED, NO_LOBBY_DETAIL);
                    return notAdmitted("Ninguém admitiu o Ouvira Notetaker a tempo. Peça ao anfitrião para admitir o robô ou use a extensão nesta reunião.");
                }
                return Step.NONE;
            case RECORDING:
            default:
                if (Duration.between(recordingSince, now).compareTo(maxDuration) >= 0) {
                    exitRule = "tempo máximo de gravação (" + maxDuration.toMinutes() + " min)";
                    return finish(null, Outcome.UPLOAD, "A reunião passou do tempo máximo do robô.");
                }
                if (others < 0) {
                    // Já teve gente e a contagem sumiu de vez: o Meet costuma esconder tudo quando só sobra o robô.
                    // Ilegível por UNKNOWN_AS_ALONE seguidos conta como sala vazia; antes disso, não decide nada.
                    if (!sawOthers) return nobodyYet(now, others);
                    if (unknownSince == null) unknownSince = now;
                    if (Duration.between(unknownSince, now).compareTo(UNKNOWN_AS_ALONE) < 0) return Step.NONE;
                } else {
                    unknownSince = null;
                }
                if (others > 0) {
                    sawOthers = true;
                    aloneSince = null;
                    return Step.NONE;
                }
                if (!sawOthers) return nobodyYet(now, others);
                if (aloneSince == null) {
                    aloneSince = now;
                    aloneFromUnknown = others < 0;
                }
                if (Duration.between(aloneSince, now).compareTo(aloneGrace) < 0) return Step.NONE;
                emptySince = aloneSince;
                exitRule = aloneFromUnknown
                        ? "não deu para contar as pessoas por " + UNKNOWN_AS_ALONE.toMinutes() + " min (contei como sala vazia) e mais "
                                + aloneGrace.toSeconds() + " s"
                        : "ficou sozinho na chamada por " + aloneGrace.toSeconds() + " s";
                return finish(null, Outcome.UPLOAD, null);
        }
    }

    /**
     * Ninguém além do robô apareceu ainda. Só uma contagem de zero, seguida, por {@link #NOBODY_CAME} encerra:
     * contagem ilegível (-1) pode ser gente que o robô não conseguiu ver, então zera o relógio.
     */
    private Step nobodyYet(Instant now, int others) {
        if (others < 0) {
            nobodySince = null;
            return Step.NONE;
        }
        if (nobodySince == null) nobodySince = now;
        if (Duration.between(nobodySince, now).compareTo(NOBODY_CAME) < 0) return Step.NONE;
        exitRule = "ninguém além do robô apareceu na chamada em " + NOBODY_CAME.toMinutes() + " min";
        return finish("ERRO", Outcome.DISCARD, NOBODY_CAME_DETAIL);
    }

    private Step backInCall() {
        outOfCallSince = null;
        return Step.NONE;
    }

    private Step outOfCall(Instant now) {
        if (outOfCallSince == null) outOfCallSince = now;
        if (Duration.between(outOfCallSince, now).compareTo(OUT_OF_CALL_GRACE) < 0) return Step.NONE;
        emptySince = outOfCallSince;
        exitRule = "a tela ficou fora da chamada, sem estado reconhecido, por " + OUT_OF_CALL_GRACE.toSeconds() + " s";
        return finish(null, Outcome.UPLOAD, OUT_OF_CALL_DETAIL);
    }

    private Step admitted(Instant now) {
        recordingSince = now;
        return move(Phase.RECORDING, "GRAVANDO", null, null);
    }

    private Step notAdmitted(String detail) {
        return finish("NAO_ADMITIDO", Outcome.NOT_ADMITTED, detail);
    }

    private Step move(Phase next, String report, Outcome outcome, String detail) {
        phase = next;
        return new Step(next, report, outcome, detail);
    }

    private Step finish(String report, Outcome outcome, String detail) {
        return move(Phase.FINISHED, report, outcome, detail);
    }
}
