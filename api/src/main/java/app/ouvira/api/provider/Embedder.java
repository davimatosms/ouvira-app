package app.ouvira.api.provider;

/** Embeddings de texto para a busca vetorial (pgvector, 384 dimensões). Vetores normalizados (norma 1). */
public interface Embedder {

    int DIMENSIONS = 384;

    float[] embed(String text);

    /** Gravado junto de cada trecho, para reindexar se o modelo mudar. */
    default String modelName() {
        return "fake";
    }
}
