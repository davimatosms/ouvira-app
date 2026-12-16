package app.ouvira.api.service;

import static app.ouvira.api.support.IdsDeTeste.u;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.AskResponse;
import app.ouvira.api.dto.MeetingDetailResponse;
import app.ouvira.api.dto.SegmentResponse;
import app.ouvira.api.dto.SpeakerResponse;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.exception.AskUnavailableException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Task;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SegmentRepository;
import app.ouvira.api.repository.SpeakerRepository;
import app.ouvira.api.repository.TaskRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class McpServerTest {

    ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    MeetingService meetingService = mock(MeetingService.class);
    MeetingAccess access = mock(MeetingAccess.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    SegmentRepository segments = mock(SegmentRepository.class);
    SpeakerRepository speakers = mock(SpeakerRepository.class);
    TaskRepository tasks = mock(TaskRepository.class);
    TaskService taskService = mock(TaskService.class);
    AskService ask = mock(AskService.class);
    McpServer server;

    @BeforeEach
    void setUp() {
        app.ouvira.api.support.IdsDeTeste.traduz(meetings, r -> r::findIdByPublicId);
        McpTools tools = new McpTools(meetingService, access, meetings, segments, speakers, tasks, taskService, ask, mapper);
        server = new McpServer(tools, mapper);
    }

    private JsonNode rpc(long user, String json) throws Exception {
        return server.handle(user, json).orElseThrow();
    }

    private String callBody(String tool, String args) {
        return "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\",\"params\":{\"name\":\"" + tool + "\",\"arguments\":" + args + "}}";
    }

    @Test
    void initializeNegociaAVersaoEDeclaraFerramentas() throws Exception {
        JsonNode r = rpc(1, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2025-03-26\",\"capabilities\":{},\"clientInfo\":{\"name\":\"x\",\"version\":\"1\"}}}");
        assertEquals("2.0", r.get("jsonrpc").asText());
        assertEquals(1, r.get("id").asInt());
        assertEquals("2025-03-26", r.at("/result/protocolVersion").asText());
        assertTrue(r.at("/result/capabilities/tools").isObject());
        assertEquals("ouvira", r.at("/result/serverInfo/name").asText());

        JsonNode unknown = rpc(1, "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"1999-01-01\"}}");
        assertEquals("2025-06-18", unknown.at("/result/protocolVersion").asText());
    }

    @Test
    void notificacaoNaoTemResposta() {
        assertTrue(server.handle(1, "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}").isEmpty());
    }

    @Test
    void toolsListTemAsCincoFerramentasSomenteLeitura() throws Exception {
        JsonNode r = rpc(1, "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/list\"}");
        JsonNode list = r.at("/result/tools");
        List<String> names = new java.util.ArrayList<>();
        list.forEach(t -> names.add(t.get("name").asText()));
        assertEquals(List.of("listar_reunioes", "obter_reuniao", "buscar_transcricao", "perguntar", "listar_tarefas"), names);
        list.forEach(t -> {
            assertEquals("object", t.at("/inputSchema/type").asText());
            assertTrue(t.at("/annotations/readOnlyHint").asBoolean());
            assertFalse(t.get("description").asText().isBlank());
        });
        assertEquals("reuniao_id", list.get(1).at("/inputSchema/required/0").asText());
    }

    @Test
    void jsonInvalidoEMetodoDesconhecido() throws Exception {
        assertEquals(McpServer.PARSE_ERROR, rpc(1, "{nao e json").at("/error/code").asInt());
        JsonNode r = rpc(1, "{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"resources/list\"}");
        assertEquals(McpServer.METHOD_NOT_FOUND, r.at("/error/code").asInt());
        assertEquals(9, r.get("id").asInt());
    }

    @Test
    void ferramentaDesconhecidaOuSemNomeViraErroDeParametros() throws Exception {
        assertEquals(McpServer.INVALID_PARAMS, rpc(1, callBody("apagar_reuniao", "{}")).at("/error/code").asInt());
        assertEquals(McpServer.INVALID_PARAMS,
                rpc(1, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{}}").at("/error/code").asInt());
        assertEquals(McpServer.INVALID_PARAMS, rpc(1, callBody("obter_reuniao", "{}")).at("/error/code").asInt());
        // o número antigo saiu com a transição do #161: só o UUID de listar_reunioes vale
        assertEquals(McpServer.INVALID_PARAMS, rpc(1, callBody("obter_reuniao", "{\"reuniao_id\":10}")).at("/error/code").asInt());
        assertEquals(McpServer.INVALID_PARAMS, rpc(1, callBody("obter_reuniao", "{\"reuniao_id\":\"10\"}")).at("/error/code").asInt());
    }

    @Test
    void loteDevolveSoAsRespostasDasRequisicoes() throws Exception {
        JsonNode r = rpc(1, "[{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"},{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}]");
        assertTrue(r.isArray());
        assertEquals(1, r.size());
    }

    @Test
    void listarReunioesUsaOIdDoTokenEOsFiltros() throws Exception {
        Meeting m = spy(new Meeting(5L, "Planejamento", "geral", "upload"));
        doReturn(10L).when(m).getId();
        when(meetings.searchReadable(eq(5L), eq("%plan%"), eq("DONE"), any(), any(), any())).thenReturn(List.of(m));

        JsonNode r = rpc(5, callBody("listar_reunioes", "{\"busca\":\"plan\",\"status\":\"done\",\"desde\":\"2026-01-01\",\"limite\":5}"));

        assertFalse(r.at("/result/isError").asBoolean());
        JsonNode payload = mapper.readTree(r.at("/result/content/0/text").asText());
        assertEquals(1, payload.get("total").asInt());
        assertEquals("Planejamento", payload.at("/reunioes/0/titulo").asText());
        assertTrue(payload.at("/reunioes/0/minha").asBoolean());
    }

    @Test
    void dataInvalidaViraErroDeFerramentaNaoDeProtocolo() throws Exception {
        JsonNode r = rpc(5, callBody("listar_reunioes", "{\"desde\":\"ontem\"}"));
        assertTrue(r.at("/result/isError").asBoolean());
        assertTrue(r.at("/result/content/0/text").asText().contains("AAAA-MM-DD"));
    }

    @Test
    void obterReuniaoTrazResumoETarefasSemAudio() throws Exception {
        MeetingDetailResponse d = new MeetingDetailResponse(new java.util.UUID(0, 10L), "Planejamento", "geral", "DONE", 600,
                OffsetDateTime.parse("2026-12-01T10:00:00Z"),
                List.of(new SpeakerResponse("SPEAKER_00", "Ana", "#111")),
                List.of(new SegmentResponse("SPEAKER_00", 75, 80, "Vamos manter o prazo.")),
                "Resumo da reunião.", List.of("Manter o prazo"),
                List.of(new TaskResponse(new java.util.UUID(0, 1L), new java.util.UUID(0, 10L), "Planejamento", "Enviar ata", "Ana", null, false, 70)));
        when(meetingService.get(5L, 10L)).thenReturn(d);

        JsonNode sem = mapper.readTree(rpc(5, callBody("obter_reuniao", "{\"reuniao_id\":\"" + u(10) + "\"}")).at("/result/content/0/text").asText());
        assertEquals("Resumo da reunião.", sem.get("resumo").asText());
        assertEquals("Manter o prazo", sem.at("/decisoes/0").asText());
        assertEquals("Enviar ata", sem.at("/tarefas/0/texto").asText());
        assertFalse(sem.has("transcricao"));
        assertFalse(sem.toString().toLowerCase().contains("audio"));

        JsonNode com = mapper.readTree(rpc(5, callBody("obter_reuniao", "{\"reuniao_id\":\"" + u(10) + "\",\"incluir_transcricao\":true}")).at("/result/content/0/text").asText());
        assertEquals("[1:15] Ana: Vamos manter o prazo.", com.get("transcricao").asText());
    }

    @Test
    void reuniaoSemAcessoVira404NoTextoDaFerramenta() throws Exception {
        when(meetingService.get(5L, 99L)).thenThrow(new NotFoundException("Reunião não encontrada."));
        JsonNode r = rpc(5, callBody("obter_reuniao", "{\"reuniao_id\":\"" + u(99) + "\"}"));
        assertTrue(r.at("/result/isError").asBoolean());
        assertEquals("Reunião não encontrada.", r.at("/result/content/0/text").asText());
    }

    @Test
    void buscarTranscricaoChecaAcessoQuandoLimitadaAUmaReuniao() throws Exception {
        when(access.readable(5L, 99L)).thenThrow(new NotFoundException("Reunião não encontrada."));
        JsonNode r = rpc(5, callBody("buscar_transcricao", "{\"consulta\":\"prazo\",\"reuniao_id\":\"" + u(99) + "\"}"));
        assertTrue(r.at("/result/isError").asBoolean());
        verify(segments, never()).searchReadable(anyLongValue(), any(), anyLongValue(), any());
    }

    @Test
    void buscarTranscricaoDevolveTrechosDasReunioesLegiveis() throws Exception {
        var seg = new app.ouvira.api.model.Segment(10L, 3L, 75_000, 80_000, "Vamos manter o prazo.");
        when(segments.searchReadable(eq(5L), eq("prazo"), eq(0L), any())).thenReturn(List.of(seg));
        Meeting m = spy(new Meeting(1L, "Planejamento", "geral", "upload"));
        doReturn(10L).when(m).getId();
        when(meetings.findAllById(any())).thenReturn(List.of(m));

        JsonNode p = mapper.readTree(rpc(5, callBody("buscar_transcricao", "{\"consulta\":\"prazo\"}")).at("/result/content/0/text").asText());

        assertEquals(1, p.get("total").asInt());
        assertEquals("Planejamento", p.at("/trechos/0/reuniao").asText());
        assertEquals(75, p.at("/trechos/0/inicioSegundos").asInt());
        // consulta curta demais não bate no banco
        JsonNode curta = rpc(5, callBody("buscar_transcricao", "{\"consulta\":\"a\"}"));
        assertTrue(curta.at("/result/isError").asBoolean());
    }

    @Test
    void perguntarReusaOAskServiceComFontes() throws Exception {
        when(ask.ask(5L, "Qual o prazo?")).thenReturn(new AskResponse("26/12.",
                List.of(new AskResponse.Citation("10", "Planejamento", 75, "Decidimos manter o prazo."))));
        JsonNode p = mapper.readTree(rpc(5, callBody("perguntar", "{\"pergunta\":\"Qual o prazo?\"}")).at("/result/content/0/text").asText());
        assertEquals("26/12.", p.get("resposta").asText());
        assertEquals("Planejamento", p.at("/fontes/0/reuniao").asText());
        assertEquals(75, p.at("/fontes/0/inicioSegundos").asInt());
    }

    @Test
    void cotaDeIaAcabadaViraErroDeFerramenta() throws Exception {
        when(ask.ask(anyLongValue(), any())).thenThrow(new AskUnavailableException("acabou"));
        JsonNode r = rpc(5, callBody("perguntar", "{\"pergunta\":\"oi\"}"));
        assertTrue(r.at("/result/isError").asBoolean());
        assertTrue(r.at("/result/content/0/text").asText().contains("cota"));
        assertTrue(rpc(5, callBody("perguntar", "{\"pergunta\":\"" + "a".repeat(501) + "\"}")).at("/result/isError").asBoolean());
    }

    @Test
    void listarTarefasFiltraPorConcluidaEPorReuniao() throws Exception {
        when(taskService.list(5L, null)).thenReturn(List.of(
                new TaskResponse(new java.util.UUID(0, 1L), new java.util.UUID(0, 10L), "P", "Enviar ata", "Ana", null, false, null),
                new TaskResponse(new java.util.UUID(0, 2L), new java.util.UUID(0, 10L), "P", "Pagar fatura", null, null, true, null)));
        JsonNode abertas = mapper.readTree(rpc(5, callBody("listar_tarefas", "{\"concluidas\":false}")).at("/result/content/0/text").asText());
        assertEquals(1, abertas.get("total").asInt());
        assertEquals("Enviar ata", abertas.at("/tarefas/0/texto").asText());

        Meeting m = spy(new Meeting(9L, "Outra", "geral", "upload"));
        doReturn(20L).when(m).getId();
        when(access.readable(5L, 20L)).thenReturn(m);
        when(tasks.findByMeetingIdOrderByIdAsc(20L)).thenReturn(List.of(new Task(20L, "Beto", "Revisar", null, null)));
        JsonNode daReuniao = mapper.readTree(rpc(5, callBody("listar_tarefas", "{\"reuniao_id\":\"" + u(20) + "\"}")).at("/result/content/0/text").asText());
        assertEquals("Revisar", daReuniao.at("/tarefas/0/texto").asText());
        verify(taskService, times(1)).list(5L, null);
    }

    private static long anyLongValue() {
        return org.mockito.ArgumentMatchers.anyLong();
    }
}
