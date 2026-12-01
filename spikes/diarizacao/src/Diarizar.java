import com.k2fsa.sherpa.onnx.*;
import java.nio.file.*;
import java.util.*;

/** Uso: Diarizar <wav> <gabarito.tsv> <embedding.onnx> <threads> <numSpeakers|-1> <threshold> [-v] */
public class Diarizar {
    public static void main(String[] a) throws Exception {
        String wav = a[0]; Path gab = Path.of(a[1]); String emb = a[2];
        int threads = Integer.parseInt(a[3]), nSpk = Integer.parseInt(a[4]); float thr = Float.parseFloat(a[5]);
        boolean verbose = a.length > 6;
        Runtime rt = Runtime.getRuntime();

        long t0 = System.nanoTime();
        OfflineSpeakerDiarizationConfig cfg = new OfflineSpeakerDiarizationConfig.Builder()
            .setSegmentation(new OfflineSpeakerSegmentationModelConfig.Builder()
                .setPyannote(new OfflineSpeakerSegmentationPyannoteModelConfig.Builder()
                    .setModel("models/sherpa-onnx-pyannote-segmentation-3-0/model.onnx").build())
                .setNumThreads(threads).build())
            .setEmbedding(new SpeakerEmbeddingExtractorConfig.Builder().setModel(emb).setNumThreads(threads).build())
            .setClustering(new FastClusteringConfig.Builder().setNumClusters(nSpk).setThreshold(thr).build())
            .setMinDurationOn(0.2f).setMinDurationOff(0.5f).build();
        OfflineSpeakerDiarization sd = new OfflineSpeakerDiarization(cfg);
        double tLoad = (System.nanoTime() - t0) / 1e9;

        WaveReader wr = new WaveReader(wav);
        if (wr.getSampleRate() != sd.getSampleRate()) throw new IllegalStateException("sample rate");
        float[] x = wr.getSamples();
        double dur = x.length / (double) wr.getSampleRate();

        t0 = System.nanoTime();
        OfflineSpeakerDiarizationSegment[] segs = sd.process(x);
        double tProc = (System.nanoTime() - t0) / 1e9;
        sd.release();

        double[][] hs = new double[segs.length][];
        for (int i = 0; i < segs.length; i++) hs[i] = new double[]{segs[i].getStart(), segs[i].getEnd(), segs[i].getSpeaker()};
        if (verbose) for (var s : segs) System.out.printf(Locale.ROOT, "[%.2f, %.2f] SPEAKER_%d%n", s.getStart(), s.getEnd(), s.getSpeaker());
        System.out.printf(Locale.ROOT, "emb=%s threads=%d nSpk=%d thr=%.2f | %s | carga=%.2fs proc=%.2fs dur=%.1fs RTF=%.3f | heapMax=%dMB%n",
            Path.of(emb).getFileName(), threads, nSpk, thr, avaliar(gab, dur, hs), tLoad, tProc, dur, tProc / dur,
            (rt.totalMemory() - rt.freeMemory()) / (1 << 20));
    }

    /** segs: {inicio_s, fim_s, falante}. Devolve "falantes_detectados=.. acc=.. DER=.. (miss fa conf)". */
    static String avaliar(Path gab, double dur, double[][] segs) throws java.io.IOException {
        // gabarito -> frames de 10 ms
        int nf = (int) Math.ceil(dur * 100);
        int[] ref = new int[nf], hyp = new int[nf];
        Arrays.fill(ref, -1); Arrays.fill(hyp, -1);
        List<String> nomes = new ArrayList<>();
        for (String l : Files.readAllLines(gab)) {
            String[] p = l.split("\t");
            if (!nomes.contains(p[2])) nomes.add(p[2]);
            fill(ref, Double.parseDouble(p[0].replace(',', '.')), Double.parseDouble(p[1].replace(',', '.')), nomes.indexOf(p[2]));
        }
        int nh = 0;
        for (var s : segs) { nh = Math.max(nh, (int) s[2] + 1); fill(hyp, s[0], s[1], (int) s[2]); }

        int nr = nomes.size();
        int[][] m = new int[nr][Math.max(nh, 1)];
        int refSpeech = 0, miss = 0, fa = 0;
        for (int i = 0; i < nf; i++) {
            if (ref[i] >= 0) { refSpeech++; if (hyp[i] < 0) miss++; else m[ref[i]][hyp[i]]++; }
            else if (hyp[i] >= 0) fa++;
        }
        // melhor mapeamento ref->hyp (injetivo) por busca exaustiva
        int best = bestMap(m, 0, new boolean[Math.max(nh, 1)]);
        int conf = refSpeech - miss - best;
        double acc = 100.0 * best / refSpeech, der = 100.0 * (miss + fa + conf) / refSpeech;
        return String.format(Locale.ROOT, "falantes_detectados=%d acc=%.1f%% DER=%.1f%% (miss %.1f%% fa %.1f%% conf %.1f%%)",
            nh, acc, der, 100.0*miss/refSpeech, 100.0*fa/refSpeech, 100.0*conf/refSpeech);
    }

    static void fill(int[] f, double s, double e, int v) {
        for (int i = (int) Math.round(s * 100); i < Math.min(f.length, (int) Math.round(e * 100)); i++) f[i] = v;
    }

    static int bestMap(int[][] m, int r, boolean[] used) {
        if (r == m.length) return 0;
        int best = bestMap(m, r + 1, used); // ref sem correspondencia
        for (int h = 0; h < used.length; h++) if (!used[h]) {
            used[h] = true; best = Math.max(best, m[r][h] + bestMap(m, r + 1, used)); used[h] = false;
        }
        return best;
    }
}
