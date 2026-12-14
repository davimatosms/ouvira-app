package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.provider.Embedder;
import app.ouvira.api.provider.FakeEmbedder;
import app.ouvira.api.repository.ChunkRepository;
import app.ouvira.api.repository.JobQueueRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChunkBackfillTest {

    private final ChunkRepository chunks = mock(ChunkRepository.class);
    private final ChunkIndexer indexer = mock(ChunkIndexer.class);
    private final Embedder onnx = mock(Embedder.class);
    private final JobQueueRepository jobs = mock(JobQueueRepository.class);

    { when(onnx.modelName()).thenReturn("multilingual-e5-small"); }

    @Test
    void indexaAsReunioesQueABuscaDevolve() {
        when(chunks.meetingsToReindex(eq("multilingual-e5-small"), anyList(), eq(5))).thenReturn(List.of(3L, 4L));

        int n = new ChunkBackfill(chunks, indexer, jobs, onnx, true, 5).runOnce();

        assertEquals(2, n);
        verify(indexer).index(3L);
        verify(indexer).index(4L);
    }

    @Test
    void comEmbedderFalsoOuDesligadoNaoFazNada() {
        assertEquals(0, new ChunkBackfill(chunks, indexer, jobs, new FakeEmbedder(), true, 5).runOnce());
        assertEquals(0, new ChunkBackfill(chunks, indexer, jobs, onnx, false, 5).runOnce());
        verifyNoInteractions(chunks, indexer);
    }

    @Test
    void umaFalhaNaoParaAsOutrasENaoETentadaDeNovo() {
        when(chunks.meetingsToReindex(anyString(), anyList(), anyInt())).thenReturn(List.of(1L, 2L), List.of());
        doThrow(new IllegalStateException("embedder caiu")).when(indexer).index(1L);
        ChunkBackfill backfill = new ChunkBackfill(chunks, indexer, jobs, onnx, true, 5);

        assertEquals(1, backfill.runOnce());
        verify(indexer).index(2L);

        backfill.runOnce();
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> skip = ArgumentCaptor.forClass(List.class);
        verify(chunks, times(2)).meetingsToReindex(anyString(), skip.capture(), anyInt());
        assertTrue(skip.getAllValues().get(1).containsAll(List.of(1L, 2L)), "ids já tentados vão na lista de pular");
    }

    @Test
    void erroNaBuscaNaoDerrubaOAgendador() {
        when(chunks.meetingsToReindex(anyString(), anyList(), anyInt())).thenThrow(new RuntimeException("banco fora"));
        assertEquals(0, new ChunkBackfill(chunks, indexer, jobs, onnx, true, 5).runOnce());
        verifyNoInteractions(indexer);
    }

    @Test
    void comJobEmAndamentoNaoIndexa() {
        when(jobs.anyProcessing()).thenReturn(true);

        assertEquals(0, new ChunkBackfill(chunks, indexer, jobs, onnx, true, 5).runOnce());
        verifyNoInteractions(indexer);
        verify(chunks, never()).meetingsToReindex(anyString(), anyList(), anyInt());
    }

    @Test
    void jobQueComecaNoMeioDoLoteParaOLote() {
        when(chunks.meetingsToReindex(eq("multilingual-e5-small"), anyList(), eq(5))).thenReturn(List.of(3L, 4L));
        when(jobs.anyProcessing()).thenReturn(false, false, true);

        assertEquals(1, new ChunkBackfill(chunks, indexer, jobs, onnx, true, 5).runOnce());
        verify(indexer).index(3L);
        verify(indexer, never()).index(4L);
    }
}
