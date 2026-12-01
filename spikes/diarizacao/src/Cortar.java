import java.nio.file.*;
import java.util.*;

/** Uso: Cortar <dirOrigem> <minutos> <dirDestino>. Copia o prefixo do reuniao.wav e corta o gabarito. */
public class Cortar {
    public static void main(String[] a) throws Exception {
        Path in = Path.of(a[0]), out = Path.of(a[2]); Files.createDirectories(out);
        double fim = Double.parseDouble(a[1]) * 60;
        byte[] w = Files.readAllBytes(in.resolve("reuniao.wav"));
        byte[] d = GerarAudio.dataChunk(w);
        int n = (int) Math.min(d.length / 2, Math.round(fim * 16000)) * 2;
        GerarLongo.escrever(out.resolve("reuniao.wav"), Arrays.copyOf(d, n));
        StringBuilder g = new StringBuilder();
        for (String l : Files.readAllLines(in.resolve("gabarito.tsv"))) {
            String[] p = l.split("\t");
            double s = Double.parseDouble(p[0]), e = Double.parseDouble(p[1]);
            if (s < fim) g.append(String.format(Locale.ROOT, "%.3f\t%.3f\t%s%n", s, Math.min(e, fim), p[2]));
        }
        Files.writeString(out.resolve("gabarito.tsv"), g.toString());
    }
}
