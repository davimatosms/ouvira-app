package app.ouvira.api.provider;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Embedder determinístico para desenvolvimento e testes: "saco de palavras" com hashing em 384 dimensões.
 * Textos com palavras em comum ficam próximos; não entende significado. Não usar em produção.
 */
public class FakeEmbedder implements Embedder {

    @Override
    public float[] embed(String text) {
        float[] v = new float[DIMENSIONS];
        String t = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        for (String w : t.split("[^\\p{L}\\p{N}]+")) {
            if (w.length() < 3) continue;
            v[Math.floorMod(w.hashCode(), DIMENSIONS)] += 1f;
        }
        double norm = 0;
        for (float x : v) norm += x * x;
        if (norm == 0) {
            v[0] = 1f;
            return v;
        }
        float inv = (float) (1 / Math.sqrt(norm));
        for (int i = 0; i < v.length; i++) v[i] *= inv;
        return v;
    }
}
