package app.ouvira.api.provider;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.stereotype.Component;

/**
 * Embeddings com ONNX Runtime dentro da JVM (sem Python): paraphrase-multilingual-MiniLM-L12-v2
 * (384 dimensões, PT-BR). Mean pooling com a máscara de atenção e normalização L2.
 * Ativa só com {@code ouvira.embedding.enabled=true} e {@code model.onnx} + {@code tokenizer.json}
 * em {@code ouvira.embedding.models-dir}; sem isso vale o {@link FakeEmbedder}.
 */
@Component
@Conditional(OnnxEmbedder.Available.class)
public class OnnxEmbedder implements Embedder, AutoCloseable {

    static final String MODEL = "model.onnx";
    static final String TOKENIZER = "tokenizer.json";
    static final int MAX_TOKENS = 256;

    static class Available implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            var env = context.getEnvironment();
            if (!env.getProperty("ouvira.embedding.enabled", Boolean.class, false)) return false;
            Path dir = Path.of(env.getProperty("ouvira.embedding.models-dir", "/opt/embeddings"));
            return Files.isRegularFile(dir.resolve(MODEL)) && Files.isRegularFile(dir.resolve(TOKENIZER));
        }
    }

    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final OrtSession session;
    private final UnigramTokenizer tokenizer;
    private final String modelName;

    public OnnxEmbedder(@Value("${ouvira.embedding.models-dir:/opt/embeddings}") String modelsDir,
                        @Value("${ouvira.embedding.model-name:paraphrase-multilingual-MiniLM-L12-v2}") String modelName)
            throws IOException, OrtException {
        Path dir = Path.of(modelsDir);
        this.tokenizer = new UnigramTokenizer(dir.resolve(TOKENIZER));
        OrtSession.SessionOptions options = new OrtSession.SessionOptions();
        options.setIntraOpNumThreads(1);
        this.session = env.createSession(dir.resolve(MODEL).toString(), options);
        this.modelName = modelName;
    }

    @Override
    public String modelName() {
        return modelName;
    }

    @Override
    public float[] embed(String text) {
        long[] ids = tokenizer.encode(text, MAX_TOKENS);
        long[] mask = new long[ids.length];
        java.util.Arrays.fill(mask, 1);
        Map<String, OnnxTensor> inputs = new HashMap<>();
        try {
            inputs.put("input_ids", OnnxTensor.createTensor(env, new long[][] {ids}));
            if (session.getInputNames().contains("attention_mask")) {
                inputs.put("attention_mask", OnnxTensor.createTensor(env, new long[][] {mask}));
            }
            if (session.getInputNames().contains("token_type_ids")) {
                inputs.put("token_type_ids", OnnxTensor.createTensor(env, new long[][] {new long[ids.length]}));
            }
            try (OrtSession.Result result = session.run(inputs)) {
                Object value = result.get(0).getValue();
                float[] v = value instanceof float[][][] seq ? meanPool(seq[0]) : ((float[][]) value)[0].clone();
                return normalize(v);
            }
        } catch (OrtException e) {
            throw new IllegalStateException("Falha ao gerar o embedding: " + e.getMessage(), e);
        } finally {
            inputs.values().forEach(OnnxTensor::close);
        }
    }

    /** Todos os tokens da entrada têm máscara 1 (uma frase por vez), então é a média simples. */
    static float[] meanPool(float[][] tokens) {
        float[] out = new float[tokens[0].length];
        for (float[] t : tokens) for (int i = 0; i < out.length; i++) out[i] += t[i];
        for (int i = 0; i < out.length; i++) out[i] /= tokens.length;
        return out;
    }

    static float[] normalize(float[] v) {
        double norm = 0;
        for (float x : v) norm += x * x;
        float inv = norm == 0 ? 1f : (float) (1 / Math.sqrt(norm));
        for (int i = 0; i < v.length; i++) v[i] *= inv;
        return v;
    }

    @PreDestroy
    @Override
    public void close() throws OrtException {
        session.close();
    }
}
