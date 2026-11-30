package app.ouvira.api.provider;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

/** Onde o áudio fica enquanto espera o processamento. É apagado no fim do pipeline. */
public interface AudioStorage {

    /** Grava o áudio e devolve a chave (nome relativo) para guardar no job. */
    String save(InputStream content, String extension) throws IOException;

    Path resolve(String key);

    boolean exists(String key);

    /** Apaga se existir; não falha se o arquivo já sumiu. */
    void delete(String key);
}
