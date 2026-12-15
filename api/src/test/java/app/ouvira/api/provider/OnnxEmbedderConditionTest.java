package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** O Perguntar só usa o modelo real com a flag ligada e os dois arquivos na pasta (a imagem traz /opt/embeddings). */
class OnnxEmbedderConditionTest {

    @Configuration
    @Import({OnnxEmbedder.class, FakeProvidersConfig.class})
    static class Cfg {}

    final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Cfg.class);

    @Test
    void desligadoUsaOFake() {
        runner.run(ctx -> assertInstanceOf(FakeEmbedder.class, ctx.getBean(Embedder.class)));
    }

    @Test
    void ligadoSemModeloUsaOFake(@TempDir Path dir) throws Exception {
        Files.write(dir.resolve(OnnxEmbedder.TOKENIZER), new byte[1]); // falta o model.onnx
        runner.withPropertyValues("ouvira.embedding.enabled=true", "ouvira.embedding.models-dir=" + dir)
                .run(ctx -> assertInstanceOf(FakeEmbedder.class, ctx.getBean(Embedder.class)));
    }

    @Test
    void ligadoComOsArquivosCarregaDaPastaConfigurada(@TempDir Path dir) throws Exception {
        // Arquivos de mentira: o contexto tenta criar o OnnxEmbedder a partir desta pasta e falha ao ler o tokenizer.
        Files.write(dir.resolve(OnnxEmbedder.MODEL), new byte[1]);
        Files.write(dir.resolve(OnnxEmbedder.TOKENIZER), new byte[1]);
        runner.withPropertyValues("ouvira.embedding.enabled=true", "ouvira.embedding.models-dir=" + dir)
                .run(ctx -> {
                    assertNotNull(ctx.getStartupFailure());
                    assertTrue(ctx.getStartupFailure().getMessage().contains("onnxEmbedder")
                            || stack(ctx.getStartupFailure()).contains("OnnxEmbedder"));
                });
    }

    private static String stack(Throwable t) {
        var sb = new StringBuilder();
        for (Throwable c = t; c != null; c = c.getCause()) sb.append(c).append('\n');
        return sb.toString();
    }
}
