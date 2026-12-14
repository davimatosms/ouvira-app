package app.ouvira.api.service;

import app.ouvira.api.provider.Embedder;
import app.ouvira.api.provider.FakeEmbedder;
import app.ouvira.api.repository.ChunkRepository;
import app.ouvira.api.repository.JobQueueRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Indexa para o Perguntar, aos poucos, as reuniões prontas que ficaram sem trechos (processadas antes do Perguntar
 * ou com o embedder falso) ou com trechos de outro modelo. O agendador tem mais de uma thread, então o ciclo é pulado
 * enquanto houver job em PROCESSING (conferido de novo antes de cada reunião do lote), para não disputar a CPU com a
 * transcrição e a diarização. Não usa a Groq e pega poucas reuniões por ciclo. Com o {@link FakeEmbedder} não faz
 * nada: trechos falsos não servem.
 * Cada id é tentado uma vez por execução da API, para uma falha ou uma transcrição vazia não virar laço.
 */
@Component
public class ChunkBackfill {

    private static final Logger log = LoggerFactory.getLogger(ChunkBackfill.class);

    private final ChunkRepository chunks;
    private final ChunkIndexer indexer;
    private final JobQueueRepository jobs;
    private final Embedder embedder;
    private final boolean enabled;
    private final int batch;
    private final Set<Long> tried = ConcurrentHashMap.newKeySet();

    public ChunkBackfill(ChunkRepository chunks, ChunkIndexer indexer, JobQueueRepository jobs, Embedder embedder,
                         @Value("${ouvira.embedding.backfill.enabled:true}") boolean enabled,
                         @Value("${ouvira.embedding.backfill.batch:5}") int batch) {
        this.chunks = chunks;
        this.indexer = indexer;
        this.jobs = jobs;
        this.embedder = embedder;
        this.enabled = enabled;
        this.batch = Math.max(1, batch);
    }

    @Scheduled(initialDelayString = "${ouvira.embedding.backfill.initial-delay-ms:120000}",
               fixedDelayString = "${ouvira.embedding.backfill.delay-ms:300000}")
    public void run() {
        runOnce();
    }

    /** Devolve quantas reuniões foram indexadas neste ciclo. */
    int runOnce() {
        if (!enabled || embedder instanceof FakeEmbedder) return 0;
        List<Long> ids;
        try {
            if (jobs.anyProcessing()) return 0;
            ids = chunks.meetingsToReindex(embedder.modelName(), new ArrayList<>(tried), batch);
        } catch (RuntimeException e) {
            log.error("Falha ao buscar reuniões para indexar no Perguntar", e);
            return 0;
        }
        int ok = 0;
        for (long id : ids) {
            if (busy()) break;
            tried.add(id);
            try {
                indexer.index(id);
                ok++;
            } catch (RuntimeException e) {
                log.warn("Não foi possível indexar a reunião {} para o Perguntar: {}", id, e.getMessage());
            }
        }
        if (ok > 0) log.info("{} reuniões antigas indexadas para o Perguntar", ok);
        return ok;
    }

    /** Um job começou no meio do lote: para aqui e deixa o resto para o próximo ciclo. */
    private boolean busy() {
        try {
            return jobs.anyProcessing();
        } catch (RuntimeException e) {
            log.warn("Não foi possível conferir a fila antes de indexar: {}", e.getMessage());
            return true;
        }
    }
}
