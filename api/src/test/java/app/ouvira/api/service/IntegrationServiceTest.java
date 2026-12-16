package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.ExportRequest;
import app.ouvira.api.dto.MeetingExportResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.ExportAlreadySentException;
import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationUnavailableException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Integration;
import app.ouvira.api.model.IntegrationType;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Summary;
import app.ouvira.api.model.Task;
import app.ouvira.api.provider.TaskExporter;
import app.ouvira.api.provider.TaskExporter.*;
import app.ouvira.api.repository.IntegrationRepository;
import app.ouvira.api.repository.MeetingExportRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class IntegrationServiceTest {

    static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    IntegrationRepository repo = mock(IntegrationRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    SummaryRepository summaries = mock(SummaryRepository.class);
    TaskRepository tasks = mock(TaskRepository.class);
    MeetingExportRepository exportLog = mock(MeetingExportRepository.class);
    TokenCipher cipher = new TokenCipher(KEY);
    OAuthStateService states = new OAuthStateService("segredo", Clock.fixed(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC));
    TaskExporter notion = exporter(IntegrationType.NOTION, true);
    TaskExporter trello = exporter(IntegrationType.TRELLO, true);
    TaskExporter slack = exporter(IntegrationType.SLACK, false);   // sem variáveis: indisponível
    IntegrationService service;

    static TaskExporter exporter(IntegrationType type, boolean available) {
        TaskExporter e = mock(TaskExporter.class);
        when(e.type()).thenReturn(type);
        when(e.available()).thenReturn(available);
        return e;
    }

    @BeforeEach
    void setUp() {
        service = build(cipher);
    }

    IntegrationService build(TokenCipher c) {
        return new IntegrationService(List.of(notion, trello, slack), repo, meetings, summaries, tasks, c, states, exportLog,
                "https://app.test/", "https://api.test/");
    }

    Integration stored(long user, IntegrationType type, String token) {
        return new Integration(user, type, cipher.encrypt(token, user + ":" + type.name()), "Conta");
    }

    @Test
    void listaOsTresServicosMarcandoIndisponivelEConectado() {
        when(repo.findByOwnerId(1L)).thenReturn(List.of(stored(1, IntegrationType.NOTION, "t")));
        var list = service.list(1L);
        assertEquals(List.of("notion", "trello", "slack"), list.stream().map(r -> r.tipo()).toList());
        assertTrue(list.get(0).available());
        assertTrue(list.get(0).connected());
        assertEquals("Conta", list.get(0).account());
        assertTrue(list.get(1).available());
        assertFalse(list.get(1).connected());
        assertFalse(list.get(2).available());
    }

    @Test
    void semChaveDeCifragemTudoFicaIndisponivel() {
        var list = build(new TokenCipher("")).list(1L);
        assertTrue(list.stream().noneMatch(r -> r.available()));
        assertThrows(IntegrationUnavailableException.class, () -> build(new TokenCipher("")).connectUrl(1L, "notion"));
    }

    @Test
    void tipoDesconhecidoRetorna404() {
        assertThrows(NotFoundException.class, () -> service.connectUrl(1L, "jira"));
        assertThrows(NotFoundException.class, () -> service.disconnect(1L, "jira"));
    }

    @Test
    void servicoIndisponivelNaoGeraUrlDeConexao() {
        assertThrows(IntegrationUnavailableException.class, () -> service.connectUrl(1L, "slack"));
    }

    @Test
    void urlDeConexaoLevaStateDoUsuarioECallbackDaApi() {
        when(notion.authorizationUrl(anyString(), anyString(), anyString())).thenReturn("https://notion/authorize");
        assertEquals("https://notion/authorize", service.connectUrl(7L, "Notion").url());
        ArgumentCaptor<String> state = ArgumentCaptor.forClass(String.class);
        verify(notion).authorizationUrl(state.capture(), eq("https://api.test/api/integrations/notion/callback"),
                eq("https://app.test/app/integracoes?tipo=notion"));
        assertEquals(7L, states.verify(state.getValue()).orElseThrow().userId());
    }

    @Test
    void callbackGuardaOTokenCifradoParaOUsuarioDoState() {
        when(notion.connect("code1", "https://api.test/api/integrations/notion/callback"))
                .thenReturn(new Connection("secret_tok", "Equipe"));
        when(repo.findByOwnerIdAndType(7L, IntegrationType.NOTION)).thenReturn(Optional.empty());
        String redirect = service.handleCallback("notion", "code1", states.issue(7L, IntegrationType.NOTION), null);
        assertEquals("https://app.test/app/integracoes?tipo=notion&status=ok", redirect);
        ArgumentCaptor<Integration> saved = ArgumentCaptor.forClass(Integration.class);
        verify(repo).save(saved.capture());
        assertEquals(7L, saved.getValue().getOwnerId());
        assertFalse(saved.getValue().getAccessTokenEnc().contains("secret_tok"));
        assertEquals("Equipe", saved.getValue().getAccountName());
    }

    @Test
    void reconectarSubstituiOTokenSemCriarOutraLinha() {
        Integration existing = stored(7, IntegrationType.NOTION, "velho");
        String before = existing.getAccessTokenEnc();
        when(notion.connect(anyString(), anyString())).thenReturn(new Connection("novo", "Equipe 2"));
        when(repo.findByOwnerIdAndType(7L, IntegrationType.NOTION)).thenReturn(Optional.of(existing));
        service.handleCallback("notion", "c", states.issue(7L, IntegrationType.NOTION), null);
        verify(repo, never()).save(any());
        assertNotEquals(before, existing.getAccessTokenEnc());
        assertEquals("Equipe 2", existing.getAccountName());
    }

    @Test
    void callbackComStateInvalidoOuDeOutroServicoNaoConecta() {
        assertTrue(service.handleCallback("notion", "c", "lixo", null).endsWith("status=erro"));
        assertTrue(service.handleCallback("notion", "c", states.issue(7L, IntegrationType.SLACK), null).endsWith("status=erro"));
        assertTrue(service.handleCallback("jira", "c", "x", null).endsWith("status=erro"));
        verifyNoInteractions(repo);
        verify(notion, never()).connect(anyString(), anyString());
    }

    @Test
    void usuarioQueNegouOuFalhaVoltaParaOFrontSemErroNaApi() {
        String state = states.issue(7L, IntegrationType.NOTION);
        assertTrue(service.handleCallback("notion", null, state, "access_denied").endsWith("status=negado"));
        when(notion.connect(anyString(), anyString())).thenThrow(new IntegrationProviderException(
                IntegrationProviderException.Kind.FAILED, "x"));
        assertTrue(service.handleCallback("notion", "c", state, null).endsWith("status=erro"));
        verify(repo, never()).save(any());
    }

    @Test
    void trelloConectaPeloTokenEOutrosServicosRecusam() {
        when(trello.connect("tok", "https://api.test/api/integrations/trello/callback")).thenReturn(new Connection("tok", "Ana"));
        when(repo.findByOwnerIdAndType(1L, IntegrationType.TRELLO)).thenReturn(Optional.empty());
        when(repo.findByOwnerId(1L)).thenReturn(List.of(stored(1, IntegrationType.TRELLO, "tok")));
        assertTrue(service.connectWithToken(1L, "trello", " tok ").connected());
        verify(repo).save(any(Integration.class));
        assertThrows(BadRequestException.class, () -> service.connectWithToken(1L, "notion", "x"));
    }

    @Test
    void desconectarApagaSoDoUsuario() {
        service.disconnect(3L, "trello");
        verify(repo).deleteByOwnerIdAndType(3L, IntegrationType.TRELLO);
    }

    @Test
    void destinosUsamOTokenDecifradoDoProprioUsuario() {
        when(repo.findByOwnerIdAndType(1L, IntegrationType.TRELLO)).thenReturn(Optional.of(stored(1, IntegrationType.TRELLO, "tok-ana")));
        when(trello.targets("tok-ana")).thenReturn(List.of(new Target("l1", "A fazer", "Produto")));
        var t = service.targets(1L, "trello");
        assertEquals("A fazer", t.get(0).name());
        assertEquals("Produto", t.get(0).detail());
    }

    @Test
    void destinosSemConexaoRetornam409() {
        when(repo.findByOwnerIdAndType(1L, IntegrationType.TRELLO)).thenReturn(Optional.empty());
        assertThrows(ConflictException.class, () -> service.targets(1L, "trello"));
    }

    @Test
    void tokenQueNaoAbreMaisPedeReconexao() {
        // linha cifrada para o usuário 2 colada no usuário 1: o contexto (AAD) não confere
        when(repo.findByOwnerIdAndType(1L, IntegrationType.TRELLO)).thenReturn(Optional.of(stored(2, IntegrationType.TRELLO, "tok-bia")));
        var e = assertThrows(IntegrationProviderException.class, () -> service.targets(1L, "trello"));
        assertEquals(IntegrationProviderException.Kind.AUTH, e.getKind());
        verify(trello, never()).targets(anyString());
    }

    Meeting doneMeeting(long owner) {
        Meeting m = new Meeting(owner, "Daily", "geral", "upload");
        m.setStatus(Meeting.DONE);
        return m;
    }

    @Test
    void exportaTarefasPendentesParaOTrello() {
        Meeting reuniao = doneMeeting(1);
        when(meetings.findByIdAndOwnerId(5L, 1L)).thenReturn(Optional.of(reuniao));
        when(repo.findByOwnerIdAndType(1L, IntegrationType.TRELLO)).thenReturn(Optional.of(stored(1, IntegrationType.TRELLO, "tok")));
        Task pendente = new Task(5L, "Ana", "Fazer Y", LocalDate.of(2026, 12, 10), null);
        Task feita = new Task(5L, null, "Já feita", null, null);
        feita.setDone(true);
        when(tasks.findByMeetingIdOrderByIdAsc(5L)).thenReturn(List.of(pendente, feita));
        when(summaries.findById(5L)).thenReturn(Optional.empty());
        when(trello.export(eq("tok"), eq("l1"), any())).thenReturn(new Result(1, "https://trello.com/c/1"));

        var r = service.export(1L, 5L, new ExportRequest("trello", "l1", "tarefas"));

        assertEquals(1, r.created());
        assertEquals("tarefas", r.conteudo());
        ArgumentCaptor<Payload> p = ArgumentCaptor.forClass(Payload.class);
        verify(trello).export(eq("tok"), eq("l1"), p.capture());
        assertEquals(Content.TAREFAS, p.getValue().content());
        assertEquals(1, p.getValue().tasks().size());
        assertEquals("Fazer Y", p.getValue().tasks().get(0).text());
        assertEquals("https://app.test/app/reuniao?id=" + reuniao.getPublicId(), p.getValue().meetingUrl());
        verify(exportLog).record(1L, 5L, "trello", "tarefas", "l1", 1, "https://trello.com/c/1");
    }

    @Test
    void exportaResumoParaONotion() {
        when(meetings.findByIdAndOwnerId(5L, 1L)).thenReturn(Optional.of(doneMeeting(1)));
        when(repo.findByOwnerIdAndType(1L, IntegrationType.NOTION)).thenReturn(Optional.of(stored(1, IntegrationType.NOTION, "tok")));
        when(summaries.findById(5L)).thenReturn(Optional.of(new Summary(5L, "Resumo", List.of("D1"), "m")));
        when(tasks.findByMeetingIdOrderByIdAsc(5L)).thenReturn(List.of());
        when(notion.export(eq("tok"), eq("db1"), any())).thenReturn(new Result(1, "https://notion.so/p"));
        var r = service.export(1L, 5L, new ExportRequest("notion", "db1", "RESUMO"));
        assertEquals("https://notion.so/p", r.url());
        ArgumentCaptor<Payload> p = ArgumentCaptor.forClass(Payload.class);
        verify(notion).export(eq("tok"), eq("db1"), p.capture());
        assertEquals("Resumo", p.getValue().summaryMd());
        assertEquals(List.of("D1"), p.getValue().decisions());
    }

    @Test
    void reuniaoDeOutroUsuarioRetorna404SemTocarNoServico() {
        when(meetings.findByIdAndOwnerId(5L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.export(2L, 5L, new ExportRequest("trello", "l1", "tarefas")));
        verify(trello, never()).export(anyString(), anyString(), any());
    }

    @Test
    void membroDeEquipeNaoExportaParaIntegracoes() {
        when(meetings.findByIdAndOwnerId(5L, 2L)).thenReturn(Optional.empty());
        when(meetings.findSharedWithMember(5L, 2L)).thenReturn(Optional.of(doneMeeting(1)));
        assertThrows(NotFoundException.class, () -> service.export(2L, 5L, new ExportRequest("trello", "l1", "tarefas")));
        verify(trello, never()).export(anyString(), anyString(), any());
    }

    @Test
    void validacoesDoExport() {
        Meeting queued = new Meeting(1L, "x", "geral", "upload");
        when(meetings.findByIdAndOwnerId(6L, 1L)).thenReturn(Optional.of(queued));
        assertThrows(ConflictException.class, () -> service.export(1L, 6L, new ExportRequest("trello", "l1", "tarefas")));

        when(meetings.findByIdAndOwnerId(5L, 1L)).thenReturn(Optional.of(doneMeeting(1)));
        when(repo.findByOwnerIdAndType(1L, IntegrationType.TRELLO)).thenReturn(Optional.of(stored(1, IntegrationType.TRELLO, "tok")));
        when(tasks.findByMeetingIdOrderByIdAsc(5L)).thenReturn(List.of());
        when(summaries.findById(5L)).thenReturn(Optional.empty());
        assertThrows(BadRequestException.class, () -> service.export(1L, 5L, new ExportRequest("trello", "l1", "tarefas")));
        assertThrows(BadRequestException.class, () -> service.export(1L, 5L, new ExportRequest("trello", "l1", "resumo")));
        assertThrows(BadRequestException.class, () -> service.export(1L, 5L, new ExportRequest("trello", "l1", "tudo")));
        assertThrows(IntegrationUnavailableException.class, () -> service.export(1L, 5L, new ExportRequest("slack", "c", "resumo")));
    }

    @Test
    void envioComErroDoServicoNaoEntraNoHistoricoEErroAoGravarNaoDerrubaOEnvio() {
        when(meetings.findByIdAndOwnerId(5L, 1L)).thenReturn(Optional.of(doneMeeting(1)));
        when(repo.findByOwnerIdAndType(1L, IntegrationType.NOTION)).thenReturn(Optional.of(stored(1, IntegrationType.NOTION, "tok")));
        when(summaries.findById(5L)).thenReturn(Optional.of(new Summary(5L, "Resumo", List.of(), "m")));
        when(tasks.findByMeetingIdOrderByIdAsc(5L)).thenReturn(List.of());
        when(notion.export(eq("tok"), eq("db1"), any())).thenThrow(new IntegrationProviderException(IntegrationProviderException.Kind.RATE_LIMIT, "Muitos envios."));

        assertThrows(IntegrationProviderException.class, () -> service.export(1L, 5L, new ExportRequest("notion", "db1", "resumo")));
        verify(exportLog, never()).record(anyLong(), anyLong(), any(), any(), any(), anyInt(), any());

        reset(notion);
        when(notion.type()).thenReturn(IntegrationType.NOTION);
        when(notion.available()).thenReturn(true);
        when(notion.export(eq("tok"), eq("db1"), any())).thenReturn(new Result(1, "https://notion.so/p"));
        doThrow(new RuntimeException("banco fora")).when(exportLog).record(anyLong(), anyLong(), any(), any(), any(), anyInt(), any());
        assertEquals("https://notion.so/p", service.export(1L, 5L, new ExportRequest("notion", "db1", "resumo")).url());
    }

    @Test
    void envioRepetidoParaOMesmoDestinoPedeConfirmacao() {
        when(meetings.findByIdAndOwnerId(5L, 1L)).thenReturn(Optional.of(doneMeeting(1)));
        when(repo.findByOwnerIdAndType(1L, IntegrationType.NOTION)).thenReturn(Optional.of(stored(1, IntegrationType.NOTION, "tok")));
        when(summaries.findById(5L)).thenReturn(Optional.of(new Summary(5L, "Resumo", List.of(), "m")));
        when(tasks.findByMeetingIdOrderByIdAsc(5L)).thenReturn(List.of());
        when(exportLog.alreadySent(5L, "notion", "resumo", "db1")).thenReturn(true);
        when(notion.export(eq("tok"), anyString(), any())).thenReturn(new Result(1, "https://notion.so/p"));

        var e = assertThrows(ExportAlreadySentException.class, () -> service.export(1L, 5L, new ExportRequest("notion", " db1 ", "RESUMO")));
        assertTrue(e.getMessage().contains("já foi enviada"));
        verify(notion, never()).export(anyString(), anyString(), any());
        verify(exportLog, never()).record(anyLong(), anyLong(), any(), any(), any(), anyInt(), any());

        // Com a confirmação, envia e registra de novo.
        assertEquals("https://notion.so/p", service.export(1L, 5L, new ExportRequest("notion", "db1", "resumo", true)).url());
        verify(notion).export(eq("tok"), eq("db1"), any());
        verify(exportLog).record(1L, 5L, "notion", "resumo", "db1", 1, "https://notion.so/p");

        // Outro destino não é repetição.
        service.export(1L, 5L, new ExportRequest("notion", "db2", "resumo"));
        verify(notion).export(eq("tok"), eq("db2"), any());
    }

    @Test
    void falhaAoConferirEnviosAnterioresNaoTravaOEnvio() {
        when(meetings.findByIdAndOwnerId(5L, 1L)).thenReturn(Optional.of(doneMeeting(1)));
        when(repo.findByOwnerIdAndType(1L, IntegrationType.NOTION)).thenReturn(Optional.of(stored(1, IntegrationType.NOTION, "tok")));
        when(summaries.findById(5L)).thenReturn(Optional.of(new Summary(5L, "Resumo", List.of(), "m")));
        when(tasks.findByMeetingIdOrderByIdAsc(5L)).thenReturn(List.of());
        when(exportLog.alreadySent(anyLong(), any(), any(), any())).thenThrow(new RuntimeException("banco fora"));
        when(notion.export(eq("tok"), eq("db1"), any())).thenReturn(new Result(1, "https://notion.so/p"));
        assertEquals("https://notion.so/p", service.export(1L, 5L, new ExportRequest("notion", "db1", "resumo")).url());
    }

    @Test
    void historicoDeEnviosSoParaADona() {
        when(meetings.findByIdAndOwnerId(5L, 1L)).thenReturn(Optional.of(doneMeeting(1)));
        var item = new MeetingExportResponse("notion", "resumo", 1, "https://notion.so/p", java.time.OffsetDateTime.now());
        when(exportLog.findByMeeting(5L, 20)).thenReturn(List.of(item));
        assertEquals(List.of(item), service.exports(1L, 5L));

        when(meetings.findByIdAndOwnerId(5L, 2L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.exports(2L, 5L));
        verify(exportLog, times(1)).findByMeeting(anyLong(), anyInt());
    }
}
