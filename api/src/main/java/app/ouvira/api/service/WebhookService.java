package app.ouvira.api.service;

import app.ouvira.api.dto.WebhookDeliveryResponse;
import app.ouvira.api.dto.WebhookRequest;
import app.ouvira.api.dto.WebhookResponse;
import app.ouvira.api.dto.WebhookUpdateRequest;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.IntegrationUnavailableException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Summary;
import app.ouvira.api.model.Task;
import app.ouvira.api.model.WebhookDelivery;
import app.ouvira.api.model.WebhookEndpoint;
import app.ouvira.api.provider.UrlGuard;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import app.ouvira.api.repository.WebhookDeliveryRepository;
import app.ouvira.api.repository.WebhookEndpointRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.UnknownHostException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Webhooks de saída: cadastro (CRUD) e publicação de eventos. Publicar só grava uma linha em
 * {@code webhook_delivery}; o envio é do {@link WebhookDeliveryService}, pela fila no Postgres.
 */
@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    public static final String MEETING_READY = "meeting.ready";
    public static final String MEETING_FAILED = "meeting.failed";
    public static final String TASKS_CREATED = "tasks.created";
    public static final String TEST = "webhook.test";
    public static final List<String> EVENTS = List.of(MEETING_READY, MEETING_FAILED, TASKS_CREATED);
    static final int MAX_ENDPOINTS = 5;

    private final WebhookEndpointRepository endpoints;
    private final WebhookDeliveryRepository deliveries;
    private final MeetingRepository meetings;
    private final SummaryRepository summaries;
    private final TaskRepository tasks;
    private final TokenCipher cipher;
    private final UrlGuard.Resolver resolver;
    private final ObjectMapper mapper;
    private final String appUrl;
    private final SecureRandom random = new SecureRandom();

    public WebhookService(WebhookEndpointRepository endpoints, WebhookDeliveryRepository deliveries,
                          MeetingRepository meetings, SummaryRepository summaries, TaskRepository tasks,
                          TokenCipher cipher, UrlGuard.Resolver resolver, ObjectMapper mapper,
                          @Value("${ouvira.app-url:http://localhost:3000}") String appUrl) {
        this.endpoints = endpoints;
        this.deliveries = deliveries;
        this.meetings = meetings;
        this.summaries = summaries;
        this.tasks = tasks;
        this.cipher = cipher;
        this.resolver = resolver;
        this.mapper = mapper;
        this.appUrl = appUrl.endsWith("/") ? appUrl.substring(0, appUrl.length() - 1) : appUrl;
    }

    // ---- cadastro ----

    @Transactional(readOnly = true)
    public List<WebhookResponse> list(long userId) {
        return endpoints.findByOwnerIdOrderByIdAsc(userId).stream().map(e -> toResponse(e, null)).toList();
    }

    @Transactional
    public WebhookResponse create(long userId, WebhookRequest request) {
        if (!cipher.enabled()) {
            throw new IntegrationUnavailableException("Webhooks não estão disponíveis neste servidor.");
        }
        if (endpoints.countByOwnerId(userId) >= MAX_ENDPOINTS) {
            throw new BadRequestException("Você já tem " + MAX_ENDPOINTS + " webhooks. Apague um para criar outro.");
        }
        String url = checkUrl(request.url());
        List<String> events = checkEvents(request.events());
        String secret = "whsec_" + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes(24));
        WebhookEndpoint saved = endpoints.save(new WebhookEndpoint(userId, url, cipher.encrypt(secret, context(userId)), events));
        return toResponse(saved, secret);
    }

    @Transactional
    public WebhookResponse update(long userId, long id, WebhookUpdateRequest request) {
        WebhookEndpoint e = find(userId, id);
        if (request.url() != null) e.setUrl(checkUrl(request.url()));
        if (request.events() != null) e.setEventList(checkEvents(request.events()));
        if (request.active() != null) {
            if (request.active()) e.enable();
            else e.disable("Desativado por você.");
        }
        return toResponse(e, null);
    }

    @Transactional
    public void delete(long userId, long id) {
        endpoints.delete(find(userId, id));
    }

    @Transactional(readOnly = true)
    public List<WebhookDeliveryResponse> deliveries(long userId, long id) {
        find(userId, id);
        return deliveries.findTop50ByEndpointIdOrderByIdDesc(id).stream().map(WebhookService::toResponse).toList();
    }

    /** Envia um evento de teste ao endpoint (mesmo desativado). Entra na fila e o resultado aparece nas entregas. */
    @Transactional
    public WebhookDeliveryResponse test(long userId, long id) {
        WebhookEndpoint e = find(userId, id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("message", "Evento de teste do Ouvira.");
        return toResponse(enqueue(e, TEST, data));
    }

    /**
     * Reenvia uma entrega que falhou: cria uma entrega nova na fila com o mesmo evento e o mesmo corpo (inclusive o
     * {@code id} do evento, para quem recebe poder ignorar repetidos). A entrega antiga fica como registro.
     */
    @Transactional
    public WebhookDeliveryResponse retry(long userId, long id, long deliveryId) {
        WebhookEndpoint e = find(userId, id);
        WebhookDelivery old = deliveries.findById(deliveryId)
                .filter(d -> d.getEndpointId().equals(e.getId()))
                .orElseThrow(() -> new NotFoundException("Entrega não encontrada."));
        if (!e.isActive()) throw new ConflictException("Este webhook está desativado. Reative antes de reenviar.");
        if (!WebhookDelivery.FAILED.equals(old.getStatus())) {
            throw new ConflictException("Só dá para reenviar uma entrega que falhou.");
        }
        return toResponse(deliveries.save(new WebhookDelivery(e.getId(), old.getEvent(), old.getPayloadJson())));
    }

    // ---- eventos ----

    /** Reunião pronta: {@code meeting.ready} e, se a IA achou tarefas, {@code tasks.created}. Nunca lança. */
    public void meetingReady(long ownerId, long meetingId) {
        try {
            Meeting m = meetings.findById(meetingId).orElse(null);
            if (m == null) return;
            List<WebhookEndpoint> active = endpoints.findByOwnerIdAndActiveTrue(ownerId);
            if (active.isEmpty()) return;
            Summary summary = summaries.findById(meetingId).orElse(null);
            List<Task> taskList = tasks.findByMeetingIdOrderByIdAsc(meetingId);

            Map<String, Object> ready = meetingData(m);
            ready.put("summary", summary == null ? "" : summary.getSummaryMd());
            ready.put("decisions", summary == null ? List.of() : List.copyOf(summary.getDecisions()));
            ready.put("openQuestions", summary == null ? List.of() : List.copyOf(summary.getOpenQuestions()));
            ready.put("tasks", taskMaps(taskList));
            publish(active, MEETING_READY, ready);

            if (!taskList.isEmpty()) {
                Map<String, Object> created = meetingData(m);
                created.put("tasks", taskMaps(taskList));
                publish(active, TASKS_CREATED, created);
            }
        } catch (RuntimeException e) {
            log.warn("Não foi possível enfileirar webhooks da reunião {}: {}", meetingId, e.getMessage());
        }
    }

    /** Reunião que falhou de vez: {@code meeting.failed}. Nunca lança. */
    public void meetingFailed(long ownerId, long meetingId, String errorCode) {
        try {
            Meeting m = meetings.findById(meetingId).orElse(null);
            if (m == null) return;
            List<WebhookEndpoint> active = endpoints.findByOwnerIdAndActiveTrue(ownerId);
            if (active.isEmpty()) return;
            Map<String, Object> data = meetingData(m);
            data.put("errorCode", errorCode);
            publish(active, MEETING_FAILED, data);
        } catch (RuntimeException e) {
            log.warn("Não foi possível enfileirar webhook de falha da reunião {}: {}", meetingId, e.getMessage());
        }
    }

    private void publish(List<WebhookEndpoint> active, String event, Map<String, Object> data) {
        for (WebhookEndpoint e : active) {
            if (e.subscribesTo(event)) enqueue(e, event, data);
        }
    }

    private WebhookDelivery enqueue(WebhookEndpoint endpoint, String event, Map<String, Object> data) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("id", "evt_" + UUID.randomUUID().toString().replace("-", ""));
        envelope.put("event", event);
        envelope.put("createdAt", OffsetDateTime.now().toString());
        envelope.put("data", data);
        try {
            return deliveries.save(new WebhookDelivery(endpoint.getId(), event, mapper.writeValueAsString(envelope)));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Não foi possível montar o evento.", ex);
        }
    }

    private Map<String, Object> meetingData(Meeting m) {
        Map<String, Object> meeting = new LinkedHashMap<>();
        meeting.put("id", m.getPublicId().toString());
        meeting.put("title", m.getTitle());
        meeting.put("type", m.getType());
        meeting.put("durationSec", m.getDurationS());
        meeting.put("createdAt", m.getCreatedAt() == null ? null : m.getCreatedAt().toString());
        meeting.put("url", appUrl + "/app/reuniao/?id=" + m.getPublicId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("meeting", meeting);
        return data;
    }

    private static List<Map<String, Object>> taskMaps(List<Task> list) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Task t : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getPublicId().toString());
            m.put("text", t.getDescription());
            m.put("owner", t.getAssignee());
            m.put("due", t.getDueDate() == null ? null : t.getDueDate().toString());
            m.put("done", t.isDone());
            out.add(m);
        }
        return out;
    }

    // ---- apoio ----

    static String context(long userId) {
        return "webhook:" + userId;
    }

    private WebhookEndpoint find(long userId, long id) {
        return endpoints.findByIdAndOwnerId(id, userId)
                .orElseThrow(() -> new NotFoundException("Webhook não encontrado."));
    }

    /** Forma da URL e DNS público já no cadastro; o envio confere de novo a cada tentativa. */
    private String checkUrl(String raw) {
        try {
            var uri = UrlGuard.parse(raw);
            UrlGuard.resolvePublic(uri.getHost(), resolver);
            return uri.toString();
        } catch (UrlGuard.InvalidUrlException e) {
            throw new BadRequestException(e.getMessage());
        } catch (UrlGuard.BlockedAddressException e) {
            throw new BadRequestException("Essa URL aponta para uma rede interna e não é aceita.");
        } catch (UnknownHostException e) {
            throw new BadRequestException("Não consegui encontrar esse endereço. Confira a URL.");
        }
    }

    private static List<String> checkEvents(List<String> events) {
        if (events == null || events.isEmpty()) throw new BadRequestException("Escolha pelo menos um evento.");
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String ev : events) {
            if (ev == null || !EVENTS.contains(ev.trim())) throw new BadRequestException("Evento desconhecido: " + ev + ".");
            set.add(ev.trim());
        }
        return List.copyOf(set);
    }

    private byte[] randomBytes(int n) {
        byte[] b = new byte[n];
        random.nextBytes(b);
        return b;
    }

    static WebhookResponse toResponse(WebhookEndpoint e, String secret) {
        return new WebhookResponse(e.getPublicId(), e.getUrl(), e.getEventList(), e.isActive(), e.getFailureCount(),
                e.getDisabledReason(), e.getCreatedAt(), secret);
    }

    static WebhookDeliveryResponse toResponse(WebhookDelivery d) {
        return new WebhookDeliveryResponse(d.getPublicId(), d.getEvent(), d.getStatus(), d.getAttempts(),
                d.getLastStatusCode(), d.getLastError(), d.getCreatedAt(), d.getNextTryAt(), d.getDeliveredAt());
    }
}
