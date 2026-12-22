package app.ouvira.api.dto;

/** {@code show}: a tela pode abrir a pergunta de feedback sozinha. Verdadeiro no máximo uma vez por pessoa. */
public record FeedbackPromptResponse(boolean show) {}
