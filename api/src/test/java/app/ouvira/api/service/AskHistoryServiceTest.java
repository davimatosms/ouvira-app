package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.AskHistoryResponse;
import app.ouvira.api.dto.AskResponse;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.repository.AskHistoryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AskHistoryServiceTest {

    AskHistoryRepository repo = mock(AskHistoryRepository.class);
    AskHistoryService service = new AskHistoryService(repo, new ObjectMapper());

    static final AskResponse RESPOSTA = new AskResponse("26/12.",
            List.of(new AskResponse.Citation("10", "Planejamento", 75, "Prazo mantido.")));

    @Test
    void gravaPerguntaRespostaECitacoesEmJson() {
        service.record(3L, "Qual o prazo?", RESPOSTA);

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(repo).insert(eq(3L), eq("Qual o prazo?"), eq("26/12."), json.capture());
        assertTrue(json.getValue().contains("\"meetingId\":\"10\""));
    }

    @Test
    void falhaAoGravarNaoSobe() {
        doThrow(new RuntimeException("banco fora")).when(repo).insert(anyLong(), any(), any(), any());
        assertDoesNotThrow(() -> service.record(3L, "a", RESPOSTA));
    }

    @Test
    void listaComLimitePadraoEMaximoELeAsCitacoes() {
        String json = "[{\"meetingId\":\"10\",\"meetingTitle\":\"Planejamento\",\"startSec\":75,\"quote\":\"Prazo mantido.\"}]";
        when(repo.findByUser(eq(3L), anyInt())).thenReturn(List.of(
                new AskHistoryRepository.Row(9L, "Qual o prazo?", "26/12.", json, OffsetDateTime.now()),
                new AskHistoryRepository.Row(8L, "Velha", "x", "não é json", OffsetDateTime.now())));

        List<AskHistoryResponse> r = service.list(3L, null);
        verify(repo).findByUser(3L, AskHistoryService.DEFAULT_LIMIT);
        assertEquals("9", r.get(0).id());
        assertEquals(75, r.get(0).citations().get(0).startSec());
        assertEquals(List.of(), r.get(1).citations());

        service.list(3L, 500);
        verify(repo).findByUser(3L, AskHistoryService.MAX_LIMIT);
        service.list(3L, 0);
        verify(repo).findByUser(3L, 1);
    }

    @Test
    void apagarDeOutraPessoaDa404() {
        when(repo.delete(3L, 9L)).thenReturn(true);
        assertDoesNotThrow(() -> service.delete(3L, 9L));
        assertThrows(NotFoundException.class, () -> service.delete(4L, 9L));
    }

    @Test
    void apagaPeloIdPublicoENumeroAindaVale() {
        java.util.UUID publico = java.util.UUID.randomUUID();
        when(repo.deleteByPublicId(3L, publico)).thenReturn(true);
        when(repo.delete(3L, 9L)).thenReturn(true);
        assertDoesNotThrow(() -> service.delete(3L, publico.toString()));
        assertDoesNotThrow(() -> service.delete(3L, "9"));
        assertThrows(NotFoundException.class, () -> service.delete(4L, publico.toString()));
        assertThrows(NotFoundException.class, () -> service.delete(3L, "nao-e-uuid"));
    }

    @Test
    void listaUsaOIdPublico() {
        java.util.UUID publico = java.util.UUID.randomUUID();
        when(repo.findByUser(eq(3L), anyInt())).thenReturn(List.of(
                new AskHistoryRepository.Row(9L, "P", "R", "[]", OffsetDateTime.now(), publico)));
        assertEquals(publico.toString(), service.list(3L, null).get(0).id());
    }
}
