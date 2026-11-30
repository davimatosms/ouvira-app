package app.ouvira.api.provider;

public interface LlmClient {
    /** Resposta em JSON validado (Bean Validation) e convertida para o tipo pedido. */
    <T> T structured(String prompt, Class<T> schema);

    /** Nome do modelo, gravado junto do resumo. */
    default String modelName() {
        return "fake";
    }
}
