package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class SherpaDiarizerConditionTest {

    @Configuration
    @Import({SherpaDiarizer.class, FakeProvidersConfig.class})
    static class Cfg {}

    final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Cfg.class);

    @Test
    void desligadoUsaOFake() {
        runner.run(ctx -> assertFalse(ctx.getBean(Diarizer.class) instanceof SherpaDiarizer));
    }

    @Test
    void ligadoSemModelosUsaOFake(@TempDir Path dir) {
        runner.withPropertyValues("ouvira.diarization.enabled=true", "ouvira.diarization.models-dir=" + dir)
                .run(ctx -> assertFalse(ctx.getBean(Diarizer.class) instanceof SherpaDiarizer));
    }

    @Test
    void ligadoComModelosUsaOSherpa(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("sherpa-onnx-pyannote-segmentation-3-0"));
        Files.write(dir.resolve(SherpaDiarizer.SEGMENTATION), new byte[1]);
        Files.write(dir.resolve(SherpaDiarizer.EMBEDDING), new byte[1]);
        runner.withPropertyValues("ouvira.diarization.enabled=true", "ouvira.diarization.models-dir=" + dir)
                .run(ctx -> assertInstanceOf(SherpaDiarizer.class, ctx.getBean(Diarizer.class)));
    }
}
