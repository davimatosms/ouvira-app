package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class EmbedderTest {

    static double dot(float[] a, float[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) s += a[i] * b[i];
        return s;
    }

    @Test
    void falsoEDeterministicoNormalizadoEAproximaTextosParecidos() {
        FakeEmbedder e = new FakeEmbedder();
        float[] a = e.embed("Qual o prazo de entrega do projeto?");
        assertArrayEquals(a, e.embed("Qual o prazo de entrega do projeto?"));
        assertEquals(Embedder.DIMENSIONS, a.length);
        assertEquals(1.0, dot(a, a), 1e-5);
        assertTrue(dot(a, e.embed("Decidimos manter o prazo de entrega")) > dot(a, e.embed("Almoço no restaurante novo")));
        assertEquals(1.0, dot(e.embed(""), e.embed("")), 1e-5);
    }

    @Test
    void tokenizadorUnigramEscolheASegmentacaoDeMaiorPontuacao() throws Exception {
        String json = """
                {"model":{"type":"Unigram","unk_id":3,"vocab":[["<s>",0],["<pad>",0],["</s>",0],["<unk>",0],
                 ["▁",-2],["▁o",-3],["▁prazo",-4],["pra",-6],["zo",-6],["▁p",-5],["r",-5],["a",-5]]}}""";
        UnigramTokenizer t = new UnigramTokenizer(new ObjectMapper().readTree(json));

        assertArrayEquals(new long[] {0, 5, 6, 2}, t.encode("o  prazo", 16));
        assertArrayEquals(new long[] {0, 5, 4, 3, 2}, t.encode("o ç", 16)); // "ç" fora do vocabulário vira <unk>
        assertArrayEquals(new long[] {0, 2}, t.encode("", 16));
        assertEquals(4, t.encode("o prazo o prazo", 4).length);
    }
}
