package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.MeetingSummary;
import app.ouvira.api.provider.LlmClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SummaryServiceTest {

    static final java.time.LocalDate D = java.time.LocalDate.of(2026, 12, 13);

    @Test
    void promptTrazADataDaReuniaoComDiaDaSemana() {
        String p = service.mapPrompt("geral", "texto", 1, 1, D);
        assertTrue(p.contains("DATA DA REUNIÃO: 2026-12-13 (domingo)"));
        assertTrue(p.contains("AAAA-MM-DD"));
        assertTrue(service.reducePrompt("geral", List.of(result("P", List.of(), List.of())), D)
                .contains("DATA DA REUNIÃO: 2026-12-13 (domingo)"));
    }

    LlmClient llm = mock(LlmClient.class);
    SummaryService service = new SummaryService(llm, new ObjectMapper());

    static MeetingSummary result(String md, List<String> decisions, List<MeetingSummary.Task> tasks) {
        return new MeetingSummary(md, decisions, tasks);
    }

    static List<Aligner.Turn> turns(int count, int charsEach) {
        List<Aligner.Turn> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(new Aligner.Turn(i % 2 == 0 ? "SPEAKER_00" : "SPEAKER_01", i * 10_000L, i * 10_000L + 9_000,
                    "x".repeat(charsEach)));
        }
        return out;
    }

    @Test
    void calendarioListaOsProximos14DiasMarcandoASemana() {
        String c = SummaryService.calendar(LocalDate.of(2026, 12, 22)); // terça
        assertTrue(c.contains("2026-12-25 (sexta-feira) [esta semana]"));
        assertTrue(c.contains("2026-12-27 (domingo) [esta semana]\n2026-12-28 (segunda-feira) [semana que vem]"));
        assertTrue(c.contains("2026-12-31 (quinta-feira) [semana que vem]\n2027-01-01 (sexta-feira) [semana que vem]"));
        assertFalse(c.contains("2026-12-22"));
        assertTrue(c.endsWith("2027-01-05 (terça-feira) [daqui a duas semanas]"));
        assertEquals(15, c.lines().count());
        // segunda e domingo: os dois extremos ainda alcançam a semana que vem inteira
        assertTrue(SummaryService.calendar(LocalDate.of(2026, 12, 21)).contains("2027-01-03 (domingo) [semana que vem]"));
        assertTrue(SummaryService.calendar(LocalDate.of(2026, 11, 29)).contains("2026-11-30 (segunda-feira) [semana que vem]\n2026-12-01 (terça-feira) [semana que vem]"));
    }

    @Test
    void promptSeparaQueVemDeDaSemanaQueVem() {
        String p = service.mapPrompt("geral", "x", 1, 1, LocalDate.of(2026, 12, 22));
        assertTrue(p.contains("inclusive quando a fala disser só \"que vem\" (\"sexta que vem\")"));
        assertTrue(p.contains("Só com \"da semana que vem\" ou \"da próxima semana\""));
        assertTrue(p.contains("2026-12-25 (sexta-feira) [esta semana]")); // "sexta que vem": primeira linha
        assertTrue(p.contains("2027-01-01 (sexta-feira) [semana que vem]")); // "sexta da semana que vem"
    }

    @Test
    void transcricaoCurtaFazUmaChamadaSo() {
        when(llm.structured(anyString(), eq(MeetingSummary.class)))
                .thenReturn(result("Resumo", List.of("D"), List.of()));

        MeetingSummary r = service.summarize(turns(4, 100), "daily", D);

        assertEquals("Resumo", r.summaryMd());
        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(llm, times(1)).structured(prompt.capture(), eq(MeetingSummary.class));
        assertTrue(prompt.getValue().contains("[00:00] Falante 1:"));
        assertTrue(prompt.getValue().contains("[00:10] Falante 2:"));
        assertTrue(prompt.getValue().contains("Não invente"));
        assertTrue(prompt.getValue().contains("reuniões diárias"));
    }

    @Test
    void transcricaoLongaDivideEmBlocosEFazReduce() {
        // 60 trechos de 1000 caracteres = ~60k chars = ~15k tokens: 7 blocos de até ~10k chars.
        when(llm.structured(anyString(), eq(MeetingSummary.class))).thenAnswer(i -> {
            String prompt = i.getArgument(0);
            if (prompt.contains("RESUMOS PARCIAIS")) return result("Final", List.of("D1"), List.of());
            return result("Parcial", List.of("D"), List.of(new MeetingSummary.Task("Tarefa", "Ana", null, 10)));
        });

        MeetingSummary r = service.summarize(turns(60, 1000), "geral", D);

        assertEquals("Final", r.summaryMd());
        ArgumentCaptor<String> prompts = ArgumentCaptor.forClass(String.class);
        verify(llm, times(8)).structured(prompts.capture(), eq(MeetingSummary.class));
        List<String> all = prompts.getAllValues();
        assertTrue(all.get(0).contains("parte 1 de 7"));
        assertTrue(all.get(6).contains("parte 7 de 7"));
        assertTrue(all.get(7).contains("RESUMOS PARCIAIS"));
        assertTrue(all.get(7).contains("Parcial"));
        for (int i = 0; i < 7; i++) assertTrue(all.get(i).length() < 10_000 + 4_000);
    }

    @Test
    void blocosNaoPassamDoLimiteECortamTrechoGigante() {
        List<String> blocks = SummaryService.blocks(List.of("a ".repeat(500), "b".repeat(50)), 300);
        assertTrue(blocks.size() >= 4);
        blocks.forEach(b -> assertTrue(b.length() <= 300));
    }

    @Test
    void limpaDuplicatasELimitaDecisoes() {
        List<String> decisions = new ArrayList<>(List.of("Manter a data.", "manter a data"));
        for (int i = 0; i < 9; i++) decisions.add("Decisão " + i + " diferente");
        MeetingSummary raw = new MeetingSummary(" Resumo ", decisions, List.of(
                new MeetingSummary.Task("Enviar relatório", "Ana", null, 1),
                new MeetingSummary.Task("enviar relatorio!", "Ana", null, 2)));

        MeetingSummary clean = SummaryService.clean(raw);

        assertEquals("Resumo", clean.summaryMd());
        assertEquals(8, clean.decisions().size());
        assertEquals("Manter a data.", clean.decisions().get(0));
        assertEquals(1, clean.tasks().size());
    }

    @Test
    void jsonSemTopicosEPerguntasViraListasVazias() throws Exception {
        MeetingSummary s = new ObjectMapper().readValue(
                "{\"summaryMd\":\"R\",\"decisions\":[],\"tasks\":[]}", MeetingSummary.class);
        assertEquals(List.of(), s.topics());
        assertEquals(List.of(), s.openQuestions());
    }

    @Test
    void jsonComTopicosEPerguntasEhLido() throws Exception {
        MeetingSummary s = new ObjectMapper().readValue("""
                {"summaryMd":"R","decisions":[],"tasks":[],
                 "topics":[{"title":"Orçamento","startSec":10,"endSec":95}],
                 "openQuestions":["Quem aprova a verba?"]}""", MeetingSummary.class);
        assertEquals(new MeetingSummary.Topic("Orçamento", 10, 95), s.topics().get(0));
        assertEquals(List.of("Quem aprova a verba?"), s.openQuestions());
    }

    @Test
    void limpaTopicosEPerguntas() {
        MeetingSummary raw = new MeetingSummary("R", List.of(), List.of(), List.of(
                new MeetingSummary.Topic(" Depois ", 60, 120),
                new MeetingSummary.Topic("Fim antes do início", 30, 10),
                new MeetingSummary.Topic("  ", 0, 5),
                new MeetingSummary.Topic("Sem início", null, 5)),
                List.of("Quem paga?", "quem paga", " ", "E o prazo?"));

        MeetingSummary clean = SummaryService.clean(raw);

        assertEquals(List.of(new MeetingSummary.Topic("Fim antes do início", 30, 30),
                new MeetingSummary.Topic("Depois", 60, 120)), clean.topics());
        assertEquals(List.of("Quem paga?", "E o prazo?"), clean.openQuestions());
    }

    @Test
    void limitaQuantidadeDeTopicos() {
        List<MeetingSummary.Topic> many = new ArrayList<>();
        for (int i = 0; i < 20; i++) many.add(new MeetingSummary.Topic("T" + i, i * 10, i * 10 + 9));
        assertEquals(SummaryService.MAX_TOPICS, SummaryService.cleanTopics(many).size());
    }

    @Test
    void promptPedeTopicosEPerguntasNaMesmaChamada() {
        String p = service.mapPrompt("geral", "texto", 1, 1, D);
        assertTrue(p.contains("\"topics\""));
        assertTrue(p.contains("\"openQuestions\""));
        assertTrue(service.reducePrompt("geral", List.of(result("P", List.of(), List.of())), D).contains("topics"));
    }

    @Test
    void cadaTipoUsaSeuModelo() {
        for (String type : List.of("geral", "daily", "1:1", "entrevista", "aula", "cliente")) {
            String p = service.mapPrompt(type, "texto", 1, 1, D);
            assertTrue(p.contains("TRANSCRIÇÃO:\ntexto"), type);
        }
        assertTrue(service.mapPrompt("daily", "t", 1, 1, D).contains("Bloqueios"));
        assertTrue(service.mapPrompt("1:1", "t", 1, 1, D).contains("Feedbacks"));
        assertTrue(service.mapPrompt("entrevista", "t", 1, 1, D).contains("entrevistas"));
        assertTrue(service.mapPrompt("aula", "t", 1, 1, D).contains("Conceitos principais"));
        assertTrue(service.mapPrompt("cliente", "t", 1, 1, D).contains("clientes"));
        assertTrue(service.mapPrompt("geral", "t", 1, 1, D).contains("principais assuntos"));
        assertEquals("geral", SummaryService.normalizeType("desconhecido"));
        assertEquals("geral", SummaryService.normalizeType(null));
    }

    @Test
    void linhasMostramONomeDoMeetJuntoDoNumero() {
        List<String> lines = SummaryService.lines(List.of(
                new Aligner.Turn("nome:Davi Matos", 0, 1000, "Oi."),
                new Aligner.Turn("SPEAKER_01", 61_000, 62_000, "Olá.")));
        assertEquals(List.of("[00:00] Falante 1 (Davi Matos): Oi.", "[01:01] Falante 2: Olá."), lines);
    }
}
