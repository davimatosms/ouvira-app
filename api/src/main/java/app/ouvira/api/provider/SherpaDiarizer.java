package app.ouvira.api.provider;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.stereotype.Component;

/**
 * Diarização com sherpa-onnx (pyannote 3.0 + CAM++), portada do spike em {@code spikes/diarizacao}.
 * Os jars do sherpa-onnx não estão no Maven Central, então são carregados por reflexão de uma pasta
 * ({@code ouvira.diarization.libs-dir}); o build padrão não depende deles.
 * Entrada: WAV 16 kHz mono. Número de falantes automático (limiar 0,5).
 */
@Component
@Conditional(SherpaDiarizer.Available.class)
public class SherpaDiarizer implements Diarizer {

    static final String SEGMENTATION = "sherpa-onnx-pyannote-segmentation-3-0/model.onnx";
    static final String EMBEDDING = "3dspeaker_speech_campplus_sv_zh_en_16k-common_advanced.onnx";
    static final String PKG = "com.k2fsa.sherpa.onnx.";

    /** Ativa só com {@code ouvira.diarization.enabled=true} e os dois modelos na pasta. */
    static class Available implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            var env = context.getEnvironment();
            if (!env.getProperty("ouvira.diarization.enabled", Boolean.class, false)) return false;
            Path dir = Path.of(env.getProperty("ouvira.diarization.models-dir", "/opt/sherpa/models"));
            return Files.isRegularFile(dir.resolve(SEGMENTATION)) && Files.isRegularFile(dir.resolve(EMBEDDING));
        }
    }

    private final Path modelsDir;
    private final Path libsDir;
    private final int threads;
    private final float threshold;
    private ClassLoader loader;

    public SherpaDiarizer(@Value("${ouvira.diarization.models-dir:/opt/sherpa/models}") String modelsDir,
                          @Value("${ouvira.diarization.libs-dir:/opt/sherpa/libs}") String libsDir,
                          @Value("${ouvira.diarization.threads:2}") int threads,
                          @Value("${ouvira.diarization.threshold:0.5}") float threshold) {
        this.modelsDir = Path.of(modelsDir);
        this.libsDir = Path.of(libsDir);
        this.threads = threads;
        this.threshold = threshold;
    }

    @Override
    public synchronized List<SpeakerSegment> diarize(Path audio) {
        try {
            ClassLoader cl = loader();
            Object segmentation = build(cl, "OfflineSpeakerSegmentationPyannoteModelConfig",
                    b -> call(b, "setModel", modelsDir.resolve(SEGMENTATION).toString()));
            Object segmentationCfg = build(cl, "OfflineSpeakerSegmentationModelConfig", b -> {
                call(b, "setPyannote", segmentation);
                call(b, "setNumThreads", threads);
            });
            Object embedding = build(cl, "SpeakerEmbeddingExtractorConfig", b -> {
                call(b, "setModel", modelsDir.resolve(EMBEDDING).toString());
                call(b, "setNumThreads", threads);
            });
            Object clustering = build(cl, "FastClusteringConfig", b -> {
                call(b, "setNumClusters", -1);
                call(b, "setThreshold", threshold);
            });
            Object config = build(cl, "OfflineSpeakerDiarizationConfig", b -> {
                call(b, "setSegmentation", segmentationCfg);
                call(b, "setEmbedding", embedding);
                call(b, "setClustering", clustering);
                call(b, "setMinDurationOn", 0.2f);
                call(b, "setMinDurationOff", 0.5f);
            });

            Class<?> sdClass = cl.loadClass(PKG + "OfflineSpeakerDiarization");
            Object sd = sdClass.getConstructor(cl.loadClass(PKG + "OfflineSpeakerDiarizationConfig")).newInstance(config);
            try {
                Object wave = cl.loadClass(PKG + "WaveReader").getConstructor(String.class).newInstance(audio.toString());
                int rate = (Integer) call(wave, "getSampleRate");
                if (rate != (Integer) call(sd, "getSampleRate")) {
                    throw new IllegalStateException("O áudio da diarização precisa ser 16 kHz.");
                }
                Object[] raw = (Object[]) call(sd, "process", call(wave, "getSamples"));
                List<SpeakerSegment> out = new ArrayList<>();
                for (Object s : raw) {
                    out.add(new SpeakerSegment(Math.round((Float) call(s, "getStart") * 1000),
                            Math.round((Float) call(s, "getEnd") * 1000),
                            "SPEAKER_%02d".formatted((Integer) call(s, "getSpeaker"))));
                }
                return out;
            } finally {
                call(sd, "release");
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Falha ao usar o sherpa-onnx em " + libsDir + ": " + e.getMessage(), e);
        }
    }

    private ClassLoader loader() {
        if (loader == null) {
            List<URL> urls = new ArrayList<>();
            try (Stream<Path> files = Files.list(libsDir)) {
                for (Path p : files.filter(f -> f.toString().endsWith(".jar")).toList()) urls.add(p.toUri().toURL());
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Pasta dos jars do sherpa-onnx não encontrada: " + libsDir, e);
            }
            if (urls.isEmpty()) throw new IllegalStateException("Nenhum jar do sherpa-onnx em " + libsDir);
            loader = new URLClassLoader(urls.toArray(new URL[0]), getClass().getClassLoader());
        }
        return loader;
    }

    private interface Configure { void apply(Object builder) throws ReflectiveOperationException; }

    /** Instancia {@code <classe>.Builder}, configura e chama {@code build()}. */
    private static Object build(ClassLoader cl, String name, Configure configure) throws ReflectiveOperationException {
        Object builder = cl.loadClass(PKG + name + "$Builder").getConstructor().newInstance();
        configure.apply(builder);
        return call(builder, "build");
    }

    /** Chama o método pelo nome e número de argumentos (os boxes são desfeitos pelo Method.invoke). */
    private static Object call(Object target, String name, Object... args) throws ReflectiveOperationException {
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                try {
                    return m.invoke(target, args);
                } catch (InvocationTargetException e) {
                    if (e.getCause() instanceof RuntimeException re) throw re;
                    throw e;
                }
            }
        }
        throw new NoSuchMethodException(target.getClass().getName() + "." + name);
    }
}
