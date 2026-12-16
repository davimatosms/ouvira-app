package app.ouvira.api.service;

import app.ouvira.api.dto.ConnectUrlResponse;
import app.ouvira.api.dto.ExportRequest;
import app.ouvira.api.dto.ExportResponse;
import app.ouvira.api.dto.MeetingExportResponse;
import app.ouvira.api.dto.IntegrationResponse;
import app.ouvira.api.dto.IntegrationTargetResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.ExportAlreadySentException;
import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationProviderException.Kind;
import app.ouvira.api.exception.IntegrationUnavailableException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Integration;
import app.ouvira.api.model.IntegrationType;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Summary;
import app.ouvira.api.provider.TaskExporter;
import app.ouvira.api.provider.TaskExporter.Connection;
import app.ouvira.api.provider.TaskExporter.Content;
import app.ouvira.api.provider.TaskExporter.Payload;
import app.ouvira.api.provider.TaskExporter.TaskItem;
import app.ouvira.api.repository.IntegrationRepository;
import app.ouvira.api.repository.MeetingExportRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.security.GeneralSecurityException;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Integrações (Notion, Trello, Slack): conexão por usuário, destinos e envio de tarefas ou resumo.
 * Toda consulta filtra por dono; os tokens ficam cifrados (ver {@link TokenCipher}).
 */
@Service
public class IntegrationService {

    private static final Logger log = LoggerFactory.getLogger(IntegrationService.class);

    private final Map<IntegrationType, TaskExporter> exporters = new EnumMap<>(IntegrationType.class);
    private final IntegrationRepository integrations;
    private final MeetingRepository meetings;
    private final SummaryRepository summaries;
    private final TaskRepository tasks;
    private final TokenCipher cipher;
    private final OAuthStateService states;
    private final MeetingExportRepository exportLog;
    private final String appUrl;
    private final String apiUrl;

    public IntegrationService(List<TaskExporter> exporters, IntegrationRepository integrations, MeetingRepository meetings,
                              SummaryRepository summaries, TaskRepository tasks, TokenCipher cipher, OAuthStateService states,
                              MeetingExportRepository exportLog,
                              @Value("${ouvira.app-url:http://localhost:3000}") String appUrl,
                              @Value("${ouvira.integrations.public-api-url:http://localhost:8080}") String apiUrl) {
        exporters.forEach(e -> this.exporters.put(e.type(), e));
        this.integrations = integrations;
        this.meetings = meetings;
        this.summaries = summaries;
        this.tasks = tasks;
        this.cipher = cipher;
        this.states = states;
        this.exportLog = exportLog;
        this.appUrl = trimSlash(appUrl);
        this.apiUrl = trimSlash(apiUrl);
    }

    /** Os três serviços, com "indisponível" quando faltam as variáveis de ambiente. */
    @Transactional(readOnly = true)
    public List<IntegrationResponse> list(long userId) {
        Map<IntegrationType, Integration> mine = new EnumMap<>(IntegrationType.class);
        integrations.findByOwnerId(userId).forEach(i -> mine.put(i.getType(), i));
        return java.util.Arrays.stream(IntegrationType.values()).map(t -> {
            Integration i = mine.get(t);
            return new IntegrationResponse(t.path(), t.label(), isAvailable(t), i != null,
                    i == null ? null : i.getAccountName(), i == null ? null : i.getCreatedAt());
        }).toList();
    }

    public ConnectUrlResponse connectUrl(long userId, String tipo) {
        IntegrationType type = type(tipo);
        TaskExporter exporter = available(type);
        String url = exporter.authorizationUrl(states.issue(userId, type), callbackUrl(type), appReturnUrl(type));
        return new ConnectUrlResponse(url);
    }

    /**
     * Callback do OAuth (Notion e Slack), chamado pelo navegador sem JWT: o usuário vem do state assinado.
     * Sempre devolve a URL do front para redirecionar, com {@code status=ok} ou {@code status=erro}.
     */
    @Transactional
    public String handleCallback(String tipo, String code, String state, String providerError) {
        Optional<IntegrationType> type = IntegrationType.fromPath(tipo);
        if (type.isEmpty()) return returnUrl(null, "erro");
        Optional<OAuthStateService.State> st = states.verify(state);
        if (st.isEmpty() || st.get().type() != type.get()) return returnUrl(type.get(), "erro");
        if (providerError != null || code == null || code.isBlank() || !isAvailable(type.get())) {
            return returnUrl(type.get(), providerError != null ? "negado" : "erro");
        }
        try {
            save(st.get().userId(), type.get(), exporters.get(type.get()).connect(code, callbackUrl(type.get())));
            return returnUrl(type.get(), "ok");
        } catch (RuntimeException e) {
            log.warn("Falha ao concluir a conexão com {}: {}", type.get().label(), e.getMessage());
            return returnUrl(type.get(), "erro");
        }
    }

    /** Trello: o front recebe o token no fragmento da URL e o entrega aqui. */
    @Transactional
    public IntegrationResponse connectWithToken(long userId, String tipo, String token) {
        IntegrationType type = type(tipo);
        if (type != IntegrationType.TRELLO) throw new BadRequestException("Esta integração conecta pelo botão de autorizar.");
        TaskExporter exporter = available(type);
        Connection c = exporter.connect(token.trim(), callbackUrl(type));
        save(userId, type, c);
        return list(userId).stream().filter(r -> r.tipo().equals(type.path())).findFirst().orElseThrow();
    }

    @Transactional
    public void disconnect(long userId, String tipo) {
        integrations.deleteByOwnerIdAndType(userId, type(tipo));
    }

    public List<IntegrationTargetResponse> targets(long userId, String tipo) {
        IntegrationType type = type(tipo);
        TaskExporter exporter = available(type);
        String token = tokenOf(userId, type);
        return exporter.targets(token).stream()
                .map(t -> new IntegrationTargetResponse(t.id(), t.name(), t.detail())).toList();
    }

    public ExportResponse export(long userId, long meetingId, ExportRequest request) {
        IntegrationType type = type(request.tipo());
        Content content = content(request.conteudo());
        // dona antes de tudo: reunião de outra pessoa dá 404 mesmo com a integração fora do ar (#156)
        Meeting meeting = meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        TaskExporter exporter = available(type);
        if (!Meeting.DONE.equals(meeting.getStatus())) throw new ConflictException("Só dá para enviar reuniões prontas.");
        String token = tokenOf(userId, type);

        Summary summary = summaries.findById(meetingId).orElse(null);
        List<TaskItem> items = tasks.findByMeetingIdOrderByIdAsc(meetingId).stream()
                .filter(t -> !t.isDone())
                .map(t -> new TaskItem(t.getDescription(), t.getAssignee(), t.getDueDate())).toList();
        if (content == Content.TAREFAS && items.isEmpty()) throw new BadRequestException("Esta reunião não tem tarefas pendentes para enviar.");
        if (content == Content.RESUMO && summary == null) throw new BadRequestException("Esta reunião ainda não tem resumo.");

        String title = meeting.getTitle() == null || meeting.getTitle().isBlank() ? "Reunião sem título" : meeting.getTitle();
        Payload payload = new Payload(content, title, appUrl + "/app/reuniao?id=" + meeting.getPublicId(),
                summary == null ? "" : summary.getSummaryMd(),
                summary == null ? List.of() : List.copyOf(summary.getDecisions()),
                items);
        String targetId = request.targetId().trim();
        String conteudo = content.name().toLowerCase(Locale.ROOT);
        if (!request.confirmaReenvio() && alreadySent(meetingId, type, conteudo, targetId)) {
            throw new ExportAlreadySentException("Esta reunião já foi enviada para esse destino. Confirme para enviar de novo.");
        }
        TaskExporter.Result result = exporter.export(token, targetId, payload);
        try {
            exportLog.record(userId, meetingId, type.path(), conteudo, targetId, result.created(), result.url());
        } catch (RuntimeException e) {
            log.warn("Envio da reunião {} para {} deu certo, mas não foi registrado: {}", meetingId, type.label(), e.getMessage());
        }
        return new ExportResponse(type.path(), conteudo, result.created(), result.url());
    }

    /** Se o histórico falhar, o envio segue: melhor uma duplicata que um envio travado. */
    private boolean alreadySent(long meetingId, IntegrationType type, String conteudo, String targetId) {
        try {
            return exportLog.alreadySent(meetingId, type.path(), conteudo, targetId);
        } catch (RuntimeException e) {
            log.warn("Não foi possível conferir envios anteriores da reunião {}: {}", meetingId, e.getMessage());
            return false;
        }
    }

    /** Envios que deram certo desta reunião, mais novo primeiro (até 20). Só a dona vê. */
    @Transactional(readOnly = true)
    public List<MeetingExportResponse> exports(long userId, long meetingId) {
        meetings.findByIdAndOwnerId(meetingId, userId).orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        return exportLog.findByMeeting(meetingId, 20);
    }

    // ---- internos ----

    private void save(long userId, IntegrationType type, Connection c) {
        String enc = cipher.encrypt(c.accessToken(), context(userId, type));
        Integration existing = integrations.findByOwnerIdAndType(userId, type).orElse(null);
        if (existing == null) integrations.save(new Integration(userId, type, enc, c.account()));
        else existing.replaceToken(enc, c.account());
    }

    private String tokenOf(long userId, IntegrationType type) {
        Integration i = integrations.findByOwnerIdAndType(userId, type)
                .orElseThrow(() -> new ConflictException("Conecte o " + type.label() + " primeiro."));
        try {
            return cipher.decrypt(i.getAccessTokenEnc(), context(userId, type));
        } catch (GeneralSecurityException e) {
            log.warn("Não consegui abrir o token de {} do usuário {}", type.label(), userId);
            throw new IntegrationProviderException(Kind.AUTH, "A conexão com o " + type.label() + " precisa ser refeita. Conecte de novo.");
        }
    }

    private TaskExporter available(IntegrationType type) {
        if (!isAvailable(type)) throw new IntegrationUnavailableException(type.label() + " está indisponível neste servidor.");
        return exporters.get(type);
    }

    private boolean isAvailable(IntegrationType type) {
        TaskExporter e = exporters.get(type);
        return e != null && e.available() && cipher.enabled();
    }

    private static IntegrationType type(String tipo) {
        return IntegrationType.fromPath(tipo).orElseThrow(() -> new NotFoundException("Integração não encontrada."));
    }

    private static Content content(String value) {
        try {
            return Content.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("O conteúdo precisa ser \"tarefas\" ou \"resumo\".");
        }
    }

    private static String context(long userId, IntegrationType type) {
        return userId + ":" + type.name();
    }

    private String callbackUrl(IntegrationType type) {
        return apiUrl + "/api/integrations/" + type.path() + "/callback";
    }

    private String appReturnUrl(IntegrationType type) {
        return appUrl + "/app/integracoes?tipo=" + type.path();
    }

    private String returnUrl(IntegrationType type, String status) {
        return appUrl + "/app/integracoes?" + (type == null ? "" : "tipo=" + type.path() + "&") + "status=" + status;
    }

    private static String trimSlash(String url) {
        return url.replaceAll("/+$", "");
    }
}
