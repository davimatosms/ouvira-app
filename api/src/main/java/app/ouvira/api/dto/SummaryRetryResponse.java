package app.ouvira.api.dto;

/** Refazer resumo: {@code running} enquanto a IA resume; {@code failed} quando a última tentativa falhou de novo. */
public record SummaryRetryResponse(boolean running, boolean failed) {}
