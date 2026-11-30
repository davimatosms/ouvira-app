package app.ouvira.api.provider;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Áudio em disco local, na pasta {@code ouvira.storage.dir}. */
@Component
public class LocalAudioStorage implements AudioStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalAudioStorage.class);

    private final Path root;

    public LocalAudioStorage(@Value("${ouvira.storage.dir:./data/audio}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
    }

    @Override
    public String save(InputStream content, String extension) throws IOException {
        Files.createDirectories(root);
        String key = UUID.randomUUID() + "." + extension;
        Files.copy(content, root.resolve(key), StandardCopyOption.REPLACE_EXISTING);
        return key;
    }

    @Override
    public Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Caminho de áudio inválido.");
        }
        return path;
    }

    @Override
    public boolean exists(String key) {
        return key != null && Files.isRegularFile(resolve(key));
    }

    @Override
    public void delete(String key) {
        if (key == null) return;
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            log.warn("Não foi possível apagar o áudio {}", key, e);
        }
    }
}
