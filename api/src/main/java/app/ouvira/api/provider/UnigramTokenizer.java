package app.ouvira.api.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tokenizador Unigram (SentencePiece) lido de um {@code tokenizer.json} do Hugging Face, como o do
 * paraphrase-multilingual-MiniLM-L12-v2 (XLM-R). Normaliza (NFKC, espaços), troca espaço por "▁" e
 * escolhe a segmentação de maior pontuação (Viterbi). Devolve os ids com {@code <s>} e {@code </s>}.
 */
public class UnigramTokenizer {

    private final Map<String, Integer> ids = new HashMap<>();
    private final Map<String, Double> scores = new HashMap<>();
    private final int unk;
    private final int bos;
    private final int eos;
    private final int maxPieceLen;
    private final double unkScore;

    public UnigramTokenizer(Path tokenizerJson) throws IOException {
        this(new ObjectMapper().readTree(Files.readString(tokenizerJson)));
    }

    UnigramTokenizer(JsonNode root) {
        JsonNode model = root.path("model");
        JsonNode vocab = model.path("vocab");
        if (!vocab.isArray() || vocab.isEmpty()) throw new IllegalArgumentException("tokenizer.json sem vocabulário Unigram.");
        int max = 1;
        double min = 0;
        for (int i = 0; i < vocab.size(); i++) {
            String piece = vocab.get(i).get(0).asText();
            double score = vocab.get(i).get(1).asDouble();
            ids.put(piece, i);
            scores.put(piece, score);
            max = Math.max(max, piece.codePointCount(0, piece.length()));
            min = Math.min(min, score);
        }
        this.maxPieceLen = max;
        this.unkScore = min - 10;
        this.unk = model.path("unk_id").asInt(ids.getOrDefault("<unk>", 3));
        this.bos = ids.getOrDefault("<s>", 0);
        this.eos = ids.getOrDefault("</s>", 2);
    }

    /** Ids com {@code <s>} no início e {@code </s>} no fim, cortados em {@code maxTokens}. */
    public long[] encode(String text, int maxTokens) {
        String norm = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFKC).strip().replaceAll("\\s+", " ");
        List<Integer> body = new ArrayList<>();
        if (!norm.isEmpty()) body = viterbi("▁" + norm.replace(' ', '▁'));
        int keep = Math.min(body.size(), Math.max(0, maxTokens - 2));
        long[] out = new long[keep + 2];
        out[0] = bos;
        for (int i = 0; i < keep; i++) out[i + 1] = body.get(i);
        out[keep + 1] = eos;
        return out;
    }

    private List<Integer> viterbi(String s) {
        int[] cp = s.codePoints().toArray();
        int n = cp.length;
        double[] best = new double[n + 1];
        int[] from = new int[n + 1];
        int[] piece = new int[n + 1];
        java.util.Arrays.fill(best, Double.NEGATIVE_INFINITY);
        best[0] = 0;
        for (int end = 1; end <= n; end++) {
            for (int start = Math.max(0, end - maxPieceLen); start < end; start++) {
                if (best[start] == Double.NEGATIVE_INFINITY) continue;
                String p = new String(cp, start, end - start);
                Double sc = scores.get(p);
                int id;
                double score;
                if (sc != null) {
                    id = ids.get(p);
                    score = sc;
                } else if (end - start == 1) {
                    id = unk;
                    score = unkScore;
                } else {
                    continue;
                }
                double total = best[start] + score;
                if (total > best[end]) {
                    best[end] = total;
                    from[end] = start;
                    piece[end] = id;
                }
            }
        }
        List<Integer> rev = new ArrayList<>();
        for (int i = n; i > 0; i = from[i]) rev.add(piece[i]);
        java.util.Collections.reverse(rev);
        return rev;
    }
}
