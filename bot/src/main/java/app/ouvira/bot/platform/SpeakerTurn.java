package app.ouvira.bot.platform;

/** Um trecho em que a tela da reunião mostrou alguém falando, em milissegundos de relógio (epoch). */
public record SpeakerTurn(String name, long startEpochMs, long endEpochMs) {}
