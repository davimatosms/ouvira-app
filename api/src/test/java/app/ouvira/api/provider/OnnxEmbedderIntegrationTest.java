package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Só roda com EMBEDDING_MODELS_DIR apontando para a pasta com model.onnx e tokenizer.json
 * (na imagem: /opt/embeddings). Confere o modelo real: 384 dimensões, normalizado e com sentido.
 */
@EnabledIfEnvironmentVariable(named = "EMBEDDING_MODELS_DIR", matches = ".+")
class OnnxEmbedderIntegrationTest {

    @Test
    void carregaOModeloRealEAproximaFrasesParecidas() throws Exception {
        try (var e = new OnnxEmbedder(System.getenv("EMBEDDING_MODELS_DIR"), "paraphrase-multilingual-MiniLM-L12-v2")) {
            float[] prazo = e.embed("Qual é o prazo de entrega do projeto?");
            assertEquals(Embedder.DIMENSIONS, prazo.length);
            assertEquals(1.0, EmbedderTest.dot(prazo, prazo), 1e-4);
            double parecida = EmbedderTest.dot(prazo, e.embed("Até quando precisamos entregar o projeto?"));
            double outra = EmbedderTest.dot(prazo, e.embed("O almoço no restaurante novo estava ótimo."));
            System.out.println("EMBEDDING parecida=" + parecida + " outra=" + outra);
            assertTrue(parecida > outra);
        }
    }
}
