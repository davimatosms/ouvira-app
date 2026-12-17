package app.ouvira.bot;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reenvia o áudio que ficou como {@code pendente-sessao-<id>.ogg} na pasta de diagnóstico depois de uma falha de
 * envio, para a reunião não se perder. Enviado, o arquivo local sai. Com a API fora, fica para a próxima rodada.
 * Se a API recusa a sessão (ela já não aceita áudio), o arquivo vira {@code recusado-sessao-<id>.ogg}: não é mais
 * tentado e fica até decidirem o que fazer com ele.
 */
final class PendingUploads {

    private static final Logger log = LoggerFactory.getLogger(PendingUploads.class);
    static final Pattern NAME = Pattern.compile("pendente-sessao-(\\d+)\\.ogg");
    /** A {@link ApiClient} põe o código HTTP na mensagem da exceção ("A API respondeu HTTP 409: ..."). */
    private static final Pattern HTTP_STATUS = Pattern.compile("HTTP (\\d{3})");

    /** Quantos arquivos foram enviados, ficaram para depois e foram recusados pela API. */
    record Result(int sent, int kept, int refused) {}

    private final Path dir;
    private final SessionBackend api;

    PendingUploads(Path dir, SessionBackend api) {
        this.dir = dir;
        this.api = api;
    }

    /** Tenta cada pendente uma vez. Nunca lança: falha vira aviso no log. */
    Result retry() {
        int sent = 0, kept = 0, refused = 0;
        for (Path file : pending()) {
            Matcher m = NAME.matcher(file.getFileName().toString());
            if (!m.matches()) continue;
            long id = Long.parseLong(m.group(1));
            try {
                long meetingId = api.uploadAudio(id, file);
                Files.deleteIfExists(file);
                log.info("Áudio pendente da sessão {} enviado (reunião {}); arquivo local apagado", id, meetingId);
                sent++;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                kept++;
                break;
            } catch (Exception e) {
                if (refusedByApi(e)) {
                    refused++;
                    markRefused(id, file, e);
                } else {
                    kept++;
                    log.warn("Áudio pendente da sessão {} ainda não foi: {}. Tento de novo depois", id, e.getMessage());
                }
            }
        }
        if (sent + kept + refused > 0) log.info("Pendentes: {} enviado(s), {} para depois, {} recusado(s)", sent, kept, refused);
        return new Result(sent, kept, refused);
    }

    private List<Path> pending() {
        List<Path> files = new ArrayList<>();
        if (!Files.isDirectory(dir)) return files;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "pendente-sessao-*.ogg")) {
            for (Path f : stream) if (Files.isRegularFile(f)) files.add(f);
        } catch (IOException e) {
            log.warn("Não consegui ler a pasta de pendentes {}: {}", dir, e.getMessage());
        }
        files.sort(null);
        return files;
    }

    /** 4xx da API (menos 408 e 429, que são "tente mais tarde"): a sessão não aceita mais este áudio. */
    static boolean refusedByApi(Exception e) {
        Matcher m = HTTP_STATUS.matcher(String.valueOf(e.getMessage()));
        if (!m.find()) return false;
        int status = Integer.parseInt(m.group(1));
        return status / 100 == 4 && status != 408 && status != 429;
    }

    private void markRefused(long id, Path file, Exception e) {
        Path target = file.resolveSibling("recusado-sessao-" + id + ".ogg");
        try {
            Files.move(file, target);
            log.error("A API recusou o áudio pendente da sessão {} ({}). Guardado em {} e não será reenviado", id, e.getMessage(), target);
        } catch (IOException moveError) {
            log.error("A API recusou o áudio pendente da sessão {} ({}) e não consegui renomear {}", id, e.getMessage(), file, moveError);
        }
    }
}
