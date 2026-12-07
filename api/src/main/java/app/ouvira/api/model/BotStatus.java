package app.ouvira.api.model;

import java.util.Set;

/** Linha do tempo de uma sessão do robô. */
public enum BotStatus {
    AGENDADO, ENTRANDO, SALA_DE_ESPERA, GRAVANDO, PROCESSANDO, CONCLUIDO,
    NAO_ADMITIDO, REMOVIDO, OPT_OUT, CANCELADO, LIMITE, ERRO;

    /** O robô está ocupando uma vaga (conta no limite de robôs ao mesmo tempo). */
    public static final Set<BotStatus> ACTIVE = Set.of(ENTRANDO, SALA_DE_ESPERA, GRAVANDO);

    /** Ainda pode mudar por ação do robô ou da pessoa. */
    public static final Set<BotStatus> OPEN = Set.of(AGENDADO, ENTRANDO, SALA_DE_ESPERA, GRAVANDO);

    public boolean active() { return ACTIVE.contains(this); }
    public boolean open() { return OPEN.contains(this); }
}
