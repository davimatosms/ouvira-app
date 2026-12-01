import app.ouvira.api.provider.SherpaDiarizer;
import app.ouvira.api.provider.SpeakerSegment;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;

/**
 * Diariza pelo caminho real do api/ (SherpaDiarizer, carregamento por reflexão) e mede.
 * Uso: BenchApi <wav> <gabarito.tsv> <models-dir> <libs-dir> <threads> [limiar]
 * Compilar: javac -cp ../../api/target/classes -d out-api src-api/BenchApi.java (precisa de out/ com Diarizar)
 */
public class BenchApi {
    public static void main(String[] a) throws Exception {
        Path wav = Path.of(a[0]), gab = Path.of(a[1]);
        int threads = Integer.parseInt(a[4]);
        float thr = a.length > 5 ? Float.parseFloat(a[5]) : 0.5f;
        long bytes = Files.size(wav) - 44;
        double dur = bytes / 2 / 16000.0;
        var d = new SherpaDiarizer(a[2], a[3], threads, thr);
        long t0 = System.nanoTime();
        List<SpeakerSegment> out = d.diarize(wav);
        double t = (System.nanoTime() - t0) / 1e9;
        Map<String, Integer> ids = new LinkedHashMap<>();
        double[][] hs = new double[out.size()][];
        for (int i = 0; i < out.size(); i++) {
            var s = out.get(i);
            hs[i] = new double[]{s.startMs() / 1000.0, s.endMs() / 1000.0, ids.computeIfAbsent(s.speakerId(), k -> ids.size())};
        }
        long heapPico = 0;
        for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans())
            if (p.getType() == MemoryType.HEAP) heapPico += p.getPeakUsage().getUsed();
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        System.out.printf(Locale.ROOT, "api threads=%d dur=%.0fs tempo=%.1fs RTF=%.4f cpuProc=%.1fs heapPico=%dMB xmx=%dMB | %s%n",
            threads, dur, t, t / dur, os.getProcessCpuTime() / 1e9, heapPico >> 20, Runtime.getRuntime().maxMemory() >> 20,
            Diarizar.avaliar(gab, dur, hs));
    }
}
