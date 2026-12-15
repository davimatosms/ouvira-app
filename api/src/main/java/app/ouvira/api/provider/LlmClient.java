package app.ouvira.api.provider;

public interface LlmClient {
    /** Resposta em JSON validado (Bean Validation) e convertida para o tipo pedido. */
    <T> T structured(String prompt, Class<T> schema);

    /** Igual ao outro, mas com outro modelo (ex.: um menor para as notas ao vivo). Vazio ou null: o modelo padrão. */
    default <T> T structured(String prompt, Class<T> schema, String model) {
        return structured(prompt, schema);
    }

    /** Nome do modelo, gravado junto do resumo. */
    default String modelName() {
        return "fake";
    }
}
