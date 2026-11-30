package app.ouvira.api.model;

/** Uso acumulado de uma janela (hora ou dia) do livro {@code groq_usage}. Não é entidade JPA. */
public record GroqUsage(int audioSeconds, int requests, long tokens, Long remainingRequests, Long remainingTokens) {
    public static final GroqUsage EMPTY = new GroqUsage(0, 0, 0, null, null);
}
