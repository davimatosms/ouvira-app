package app.ouvira.api.service;

import app.ouvira.api.dto.BotSessionResponse;
import app.ouvira.api.dto.CalendarConnectionResponse;
import app.ouvira.api.dto.CalendarEventResponse;
import app.ouvira.api.dto.ConnectUrlResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.ConflictException;
import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationProviderException.Kind;
import app.ouvira.api.exception.IntegrationUnavailableException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.AutoJoinRule;
import app.ouvira.api.model.CalendarConnection;
import app.ouvira.api.model.CalendarEvent;
import app.ouvira.api.model.CalendarSeriesChoice;
import app.ouvira.api.model.CalendarType;
import app.ouvira.api.model.MeetingPlatform;
import app.ouvira.api.provider.CalendarProvider;
import app.ouvira.api.provider.CalendarProvider.AccessRevokedException;
import app.ouvira.api.provider.CalendarProvider.EventData;
import app.ouvira.api.provider.CalendarProvider.SyncResult;
import app.ouvira.api.provider.CalendarProvider.Tokens;
import app.ouvira.api.provider.CalendarProvider.Watch;
import app.ouvira.api.repository.CalendarConnectionRepository;
import app.ouvira.api.repository.CalendarEventRepository;
import app.ouvira.api.repository.CalendarSeriesChoiceRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Agenda (Google Calendar, Outlook): conexão por OAuth, sincronização incremental, avisos em tempo real com
 * polling de reserva e a lista de reuniões com o estado do robô. Os tokens ficam cifrados como nas integrações.
 */
@Service
public class CalendarService {

    private static final Logger log = LoggerFactory.getLogger(CalendarService.class);
    private static final String STATE_PREFIX = "CAL_";
    private static final Duration LOOK_BACK = Duration.ofDays(1);
    /** Cobre as 6 semanas da grade do mês atual, mesmo olhando do dia 1º. */
    private static final Duration LOOK_AHEAD = Duration.ofDays(45);
    /** De quanto em quanto tempo a agenda é lida inteira de novo (ver {@link #fullSyncDue}). */
    private static final Duration FULL_SYNC_EVERY = Duration.ofDays(1);
    /** Provedores de e-mail aberto: não dá para saber quem é "de fora" pelo domínio. */
    private static final Set<String> PUBLIC_DOMAINS = Set.of("gmail.com", "googlemail.com", "outlook.com", "hotmail.com",
            "live.com", "yahoo.com", "yahoo.com.br", "icloud.com", "uol.com.br", "bol.com.br");

    private final Map<CalendarType, CalendarProvider> providers = new EnumMap<>(CalendarType.class);
    private final CalendarConnectionRepository connections;
    private final CalendarEventRepository events;
    private final CalendarSeriesChoiceRepository seriesChoices;
    private final BotService bots;
    private final BotInvitePolicy invites;
    private final TokenCipher cipher;
    private final OAuthStateService states;
    private final ObjectMapper json;
    private final Clock clock;
    private final byte[] pushSecret;
    private final String appUrl;
    private final String apiUrl;
    private final Duration pollEvery;
    private final TransactionTemplate tx;

    public CalendarService(List<CalendarProvider> providers, CalendarConnectionRepository connections, CalendarEventRepository events,
                           CalendarSeriesChoiceRepository seriesChoices, BotService bots, BotInvitePolicy invites, TokenCipher cipher,
                           OAuthStateService states, ObjectMapper json, Clock clock,
                           PlatformTransactionManager txManager,
                           @Value("${ouvira.auth.jwt-secret}") String secret,
                           @Value("${ouvira.app-url:http://localhost:3000}") String appUrl,
                           @Value("${ouvira.integrations.public-api-url:http://localhost:8080}") String apiUrl,
                           @Value("${ouvira.calendar.poll-minutes:5}") long pollMinutes) {
        providers.forEach(p -> this.providers.put(p.type(), p));
        this.connections = connections;
        this.events = events;
        this.seriesChoices = seriesChoices;
        this.bots = bots;
        this.invites = invites;
        this.cipher = cipher;
        this.states = states;
        this.json = json;
        this.clock = clock;
        this.pushSecret = ("calendar-push:" + secret).getBytes(StandardCharsets.UTF_8);
        this.appUrl = trimSlash(appUrl);
        this.apiUrl = trimSlash(apiUrl);
        this.pollEvery = Duration.ofMinutes(pollMinutes);
        this.tx = new TransactionTemplate(txManager);
    }

    // ---- conexões ----

    @Transactional(readOnly = true)
    public List<CalendarConnectionResponse> list(long userId) {
        Map<CalendarType, CalendarConnection> mine = new EnumMap<>(CalendarType.class);
        connections.findByOwnerId(userId).forEach(c -> mine.put(c.getProvider(), c));
        boolean inviteOn = invites.availableFor(userId);
        List<CalendarConnectionResponse> out = new ArrayList<>();
        for (CalendarType t : CalendarType.values()) {
            boolean available = isAvailable(t);
            CalendarConnection c = mine.get(t);
            if (t == CalendarType.DEMO && !available && c == null) continue;   // a demonstração só aparece onde está ligada
            out.add(new CalendarConnectionResponse(t.path(), t.label(), available, c != null,
                    c == null ? null : c.getAccountEmail(), c == null ? null : c.getLastSyncedAt(),
                    c != null && "RECONNECT".equals(c.getLastError()),   // falha passageira (FAILED) não pede reconexão
                    c != null && inviteOn && available && t == CalendarType.GOOGLE && !canEditEvents(c),
                    c == null ? null : c.getSyncedUntil()));
        }
        return out;
    }

    public ConnectUrlResponse connectUrl(long userId, String tipo) {
        CalendarType type = type(tipo);
        CalendarProvider provider = available(type);
        return new ConnectUrlResponse(provider.authorizationUrl(states.issueRaw(userId, STATE_PREFIX + type.name()), callbackUrl(type),
                invites.availableFor(userId)));
    }

    /** Volta do OAuth (sem JWT; o usuário vem do state). Devolve a URL do front com status ok, negado ou erro. */
    @Transactional
    public String handleCallback(String tipo, String code, String state, String providerError) {
        Optional<CalendarType> type = CalendarType.fromPath(tipo);
        if (type.isEmpty()) return returnUrl(null, "erro");
        Optional<OAuthStateService.RawState> st = states.verifyRaw(state);
        if (st.isEmpty() || !st.get().kind().equals(STATE_PREFIX + type.get().name())) return returnUrl(type.get(), "erro");
        if (providerError != null || code == null || code.isBlank() || !isAvailable(type.get())) {
            return returnUrl(type.get(), providerError != null ? "negado" : "erro");
        }
        try {
            CalendarType t = type.get();
            long userId = st.get().userId();
            Tokens tokens = providers.get(t).exchange(code, callbackUrl(t));
            CalendarConnection c = connections.findByOwnerIdAndProvider(userId, t).orElseGet(() -> new CalendarConnection(userId, t));
            c.setTokens(seal(tokens.accessToken(), userId, t), tokens.refreshToken() == null ? null : seal(tokens.refreshToken(), userId, t),
                    at(tokens.expiresAt()), tokens.scopes(), tokens.accountEmail());
            c.setLastError(null);
            c.setSyncToken(null);
            c = connections.save(c);
            try {
                sync(c);
            } catch (RuntimeException e) {
                log.warn("Primeira sincronização da agenda {} falhou: {}", t.label(), e.getMessage());   // o polling tenta de novo
            }
            return returnUrl(t, "ok");
        } catch (RuntimeException e) {
            log.warn("Falha ao concluir a conexão com {}: {}", tipo, e.getMessage());
            return returnUrl(type.get(), "erro");
        }
    }

    @Transactional
    public void disconnect(long userId, String tipo) {
        CalendarType type = type(tipo);
        connections.findByOwnerIdAndProvider(userId, type).ifPresent(c -> {
            try {
                if (c.getWatchId() != null) providers.get(type).stopWatch(accessToken(c), c.getWatchId(), c.getWatchResourceId());
            } catch (RuntimeException e) {
                log.debug("Não consegui parar o aviso da agenda {}: {}", type.label(), e.getMessage());
            }
            for (CalendarEvent ev : events.findByConnectionId(c.getId())) bots.cancelForEvent(ev.getId(), "A agenda foi desconectada.");
            connections.delete(c);
        });
    }

    // ---- sincronização ----

    @Transactional
    public void syncMine(long userId) {
        for (CalendarConnection c : connections.findByOwnerId(userId)) {
            try {
                sync(c);
            } catch (RuntimeException e) {
                log.warn("Sincronização da agenda do usuário {} falhou: {}", userId, e.getMessage());
            }
        }
    }

    /** Sincroniza uma conexão: eventos novos, alterados e cancelados; depois o robô é reavaliado para cada um. */
    @Transactional
    public int sync(CalendarConnection c) {
        CalendarProvider provider = providers.get(c.getProvider());
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime until = now.plus(LOOK_AHEAD);
        SyncResult result;
        try {
            String token = accessToken(c);
            Instant from = now.minus(LOOK_BACK).toInstant();
            result = provider.sync(token, fullSyncDue(c, now) ? null : c.getSyncToken(), from, until.toInstant(), c.getAccountEmail());
        } catch (AccessRevokedException e) {
            c.setLastError("RECONNECT");
            connections.save(c);
            return 0;
        } catch (IntegrationProviderException e) {
            c.setLastError(e.getKind() == Kind.AUTH ? "RECONNECT" : "FAILED");
            connections.save(c);
            if (e.getKind() == Kind.AUTH) return 0;
            throw e;
        }
        if (result.accountEmail() != null && c.getAccountEmail() == null) {
            c.setTokens(c.getAccessTokenEnc(), null, c.getTokenExpiresAt(), null, result.accountEmail());
        }
        AutoJoinRule rule = bots.ruleOf(c.getOwnerId());
        Map<String, Boolean> series = new HashMap<>();
        for (CalendarSeriesChoice ch : seriesChoices.findByConnectionId(c.getId())) series.put(ch.getSeriesKey(), ch.isAutoJoin());
        Set<String> seen = new HashSet<>();
        int changed = 0;
        for (EventData data : result.events()) {
            seen.add(data.externalId());
            if (apply(c, data, rule, series, now)) changed++;
        }
        if (result.fullSync() && result.nextSyncToken() != null) {   // sem token, a lista parou no limite de páginas
            // lista completa: o que ainda está no futuro, dentro da janela lida, e não veio foi apagado na agenda
            for (CalendarEvent ev : events.findByConnectionId(c.getId())) {
                if (!seen.contains(ev.getExternalId()) && ev.getEndsAt().isAfter(now) && ev.getStartsAt().isBefore(until)) remove(ev);
            }
            c.setSyncedUntil(until);
        }
        c.setSyncToken(result.nextSyncToken());
        c.setLastSyncedAt(now);
        c.setLastError(null);
        connections.save(c);
        return changed;
    }

    /**
     * A leitura parcial (syncToken do Google, deltaLink da Microsoft) continua presa à janela da leitura completa que
     * criou o token: a reunião que já existia além dela nunca viria. Uma leitura completa por dia anda com a janela.
     */
    private static boolean fullSyncDue(CalendarConnection c, OffsetDateTime now) {
        return c.getSyncedUntil() == null || !c.getSyncedUntil().isAfter(now.plus(LOOK_AHEAD).minus(FULL_SYNC_EVERY));
    }

    private boolean apply(CalendarConnection c, EventData data, AutoJoinRule rule, Map<String, Boolean> series, OffsetDateTime now) {
        Optional<CalendarEvent> existing = events.findByConnectionIdAndExternalId(c.getId(), data.externalId());
        MeetingLinks.Link link = data.cancelled() ? null : MeetingLinks.find(data.meetingUrl()).orElse(null);
        if (link == null) {
            existing.ifPresent(this::remove);   // cancelado ou sem link de reunião
            return existing.isPresent();
        }
        CalendarEvent ev = existing.orElseGet(() -> new CalendarEvent(c.getOwnerId(), c.getId(), data.externalId()));
        // o robô no convite não é participante: não conta como convidado de fora nem recebe o e-mail da transcrição
        ev.setBotInvited(data.attendees().stream().anyMatch(a -> invites.isBot(a.email())));
        EventData guests = withoutBot(data);
        ev.update(guests.title(), at(guests.startsAt()), at(guests.endsAt()), link.url(), link.platform(), guests.organizerEmail(),
                guests.organizerSelf(), hasExternalGuests(c.getAccountEmail(), guests), attendeesJson(guests));
        // reunião repetida (#422): a data nova já chega com a escolha feita para a série
        ev.setSeriesKey(data.seriesKey());
        ev.setSeriesAutoJoin(data.seriesKey() == null ? null : series.get(data.seriesKey()));
        ev = events.save(ev);
        bots.reconcile(ev, rule, now);
        return true;
    }

    private EventData withoutBot(EventData data) {
        if (data.attendees().stream().noneMatch(a -> invites.isBot(a.email()))) return data;
        return new EventData(data.externalId(), data.title(), data.startsAt(), data.endsAt(), data.meetingUrl(), data.organizerEmail(),
                data.organizerSelf(), data.attendees().stream().filter(a -> !invites.isBot(a.email())).toList(), data.cancelled(),
                data.seriesKey());
    }

    private void remove(CalendarEvent ev) {
        bots.cancelForEvent(ev.getId(), "A reunião foi cancelada ou removida da agenda.");
        events.delete(ev);
    }

    /** Alguém de fora da empresa (domínio diferente do seu) entre os convidados. Em e-mail aberto, qualquer outro convidado conta. */
    static boolean hasExternalGuests(String accountEmail, EventData data) {
        String mine = domain(accountEmail);
        boolean open = mine == null || PUBLIC_DOMAINS.contains(mine);
        for (CalendarProvider.Attendee a : data.attendees()) {
            if (a.self()) continue;
            String d = domain(a.email());
            if (d == null) continue;
            if (open || !d.equals(mine)) return true;
        }
        return false;
    }

    private static String domain(String email) {
        if (email == null) return null;
        int at = email.lastIndexOf('@');
        return at < 0 ? null : email.substring(at + 1).toLowerCase(Locale.ROOT);
    }

    private String attendeesJson(EventData data) {
        try {
            return json.writeValueAsString(data.attendees());
        } catch (Exception e) {
            return "[]";
        }
    }

    // ---- polling de reserva e avisos em tempo real ----

    /** Roda a cada minuto: sincroniza quem passou do intervalo e mantém os avisos (watch) vivos. */
    public void pollAll() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        for (CalendarConnection c : connections.findAll()) {
            if (c.getLastError() != null && "RECONNECT".equals(c.getLastError())) continue;
            // com aviso em tempo real o polling vira só uma rede de segurança (a cada hora)
            Duration every = c.getWatchId() != null && c.getWatchExpiresAt() != null && c.getWatchExpiresAt().isAfter(now) ? Duration.ofHours(1) : pollEvery;
            if (c.getLastSyncedAt() != null && c.getLastSyncedAt().plus(every).isAfter(now)) continue;
            try {
                syncOne(c.getId());
            } catch (RuntimeException e) {
                log.warn("Polling da agenda {} falhou: {}", c.getId(), e.getMessage());
            }
        }
    }

    /** Sincroniza (e mantém o aviso em tempo real de) uma conexão numa transação própria. */
    public void syncOne(long connectionId) {
        tx.executeWithoutResult(status -> connections.findById(connectionId).ifPresent(c -> {
            sync(c);
            ensureWatch(c);
        }));
    }

    private void ensureWatch(CalendarConnection c) {
        CalendarProvider provider = providers.get(c.getProvider());
        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean needs = c.getWatchId() == null || c.getWatchExpiresAt() == null || c.getWatchExpiresAt().isBefore(now.plusDays(1));
        if (!needs || c.getLastError() != null) return;
        try {
            Watch current = c.getWatchId() == null ? null : new Watch(c.getWatchId(), c.getWatchResourceId(), c.getWatchExpiresAt().toInstant());
            String token = accessToken(c);
            Optional<Watch> w = current == null ? provider.watch(token, pushUrl(c.getProvider()), pushToken(c.getId()))
                    : provider.renewWatch(token, current, pushUrl(c.getProvider()), pushToken(c.getId()));
            w.ifPresent(x -> c.setWatch(x.id(), x.resourceId(), at(x.expiresAt())));
            connections.save(c);
        } catch (RuntimeException e) {
            log.debug("Sem aviso em tempo real para a agenda {} ({}); o polling cobre.", c.getId(), e.getMessage());
        }
    }

    /** Aviso do Google (events.watch): cabeçalhos X-Goog-*. Responde sem erro mesmo se não reconhecer. */
    public void handleGooglePush(String channelId, String channelToken, String resourceState) {
        if (channelId == null || "sync".equalsIgnoreCase(resourceState)) return;
        connections.findByWatchId(channelId).ifPresent(c -> {
            if (!validPushToken(c.getId(), channelToken)) {
                log.warn("Aviso do Google com token inválido para a conexão {}", c.getId());
                return;
            }
            trySync(c.getId());
        });
    }

    /** Aviso da Microsoft: cada item traz subscriptionId e clientState. */
    public void handleMicrosoftPush(List<Map<String, Object>> notifications) {
        for (Map<String, Object> n : notifications) {
            Object sub = n.get("subscriptionId");
            Object state = n.get("clientState");
            if (sub == null) continue;
            connections.findByWatchId(sub.toString()).ifPresent(c -> {
                if (!validPushToken(c.getId(), state == null ? null : state.toString())) return;
                trySync(c.getId());
            });
        }
    }

    private void trySync(long connectionId) {
        try {
            syncOne(connectionId);
        } catch (RuntimeException e) {
            log.warn("Sincronização por aviso falhou na conexão {}: {}", connectionId, e.getMessage());
        }
    }

    String pushToken(long connectionId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pushSecret, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(("c" + connectionId).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean validPushToken(long connectionId, String given) {
        return given != null && MessageDigest.isEqual(pushToken(connectionId).getBytes(StandardCharsets.UTF_8), given.getBytes(StandardCharsets.UTF_8));
    }

    // ---- reuniões da agenda ----

    @Transactional(readOnly = true)
    public List<CalendarEventResponse> upcoming(long userId) {
        AutoJoinRule rule = bots.ruleOf(userId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<CalendarEventResponse> out = new ArrayList<>();
        boolean inviteOn = invites.availableFor(userId);
        for (CalendarEvent ev : events.findByOwnerIdAndEndsAtAfterOrderByStartsAtAsc(userId, now)) out.add(response(ev, rule, inviteOn));
        return out;
    }

    @Transactional
    public CalendarEventResponse toggle(long userId, long eventId, Boolean autoJoin) {
        CalendarEvent ev = events.findByIdAndOwnerId(eventId, userId).orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        ev.setAutoJoin(autoJoin);
        AutoJoinRule rule = bots.ruleOf(userId);
        bots.reconcile(ev, rule, OffsetDateTime.now(clock));
        return response(ev, rule, invites.availableFor(userId));
    }

    /**
     * Põe ou tira o robô dos convidados do evento na agenda da pessoa (#472), sem avisar os outros convidados. Pôr o robô
     * também liga o robô neste evento. Só para quem tem a função e deu a permissão. Vale nas reuniões que a pessoa organiza e
     * nas que ela foi convidada (#466), quando o organizador deixa os convidados chamarem outras pessoas.
     */
    @Transactional
    public CalendarEventResponse inviteBot(long userId, long eventId, boolean invited) {
        if (!invites.availableFor(userId)) throw new NotFoundException("Reunião não encontrada.");
        CalendarEvent ev = events.findByIdAndOwnerId(eventId, userId).orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        CalendarConnection c = connections.findById(ev.getConnectionId()).orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        if (!canEditEvents(c)) throw new ConflictException("Conecte a agenda de novo e aceite a permissão de mudar os convidados.");
        try {
            providers.get(c.getProvider()).setGuest(accessToken(c), ev.getExternalId(), invites.email(), invited);
        } catch (AccessRevokedException e) {
            c.setLastError("RECONNECT");
            throw new ConflictException("Conecte a agenda de novo para pôr o robô no convite.");
        } catch (CalendarProvider.GuestInviteNotAllowedException e) {
            throw new ConflictException("O organizador desta reunião não deixa os convidados chamarem outras pessoas. "
                    + "O robô continua indo e pede para entrar.");
        } catch (IntegrationProviderException e) {
            if (ev.isOrganizerSelf() || e.getKind() != IntegrationProviderException.Kind.AUTH) throw e;
            throw new ConflictException("O Google não deixou pôr o robô no convite desta reunião, que é de outra pessoa. "
                    + "O robô continua indo e pede para entrar.");
        }
        ev.setBotInvited(invited);
        if (invited) ev.setAutoJoin(true);
        AutoJoinRule rule = bots.ruleOf(userId);
        bots.reconcile(ev, rule, OffsetDateTime.now(clock));
        return response(ev, rule, true);
    }

    private boolean canEditEvents(CalendarConnection c) {
        CalendarProvider p = providers.get(c.getProvider());
        return p != null && p.canEditEvents(c.getScopes());
    }

    /**
     * Escolha do robô para a série inteira (#422): {@code true}/{@code false} vale para todas as datas, inclusive as que
     * ainda vão chegar; {@code null} volta à regra geral. A escolha feita numa data continua valendo mais que a da série.
     */
    @Transactional
    public CalendarEventResponse toggleSeries(long userId, long eventId, Boolean autoJoin) {
        CalendarEvent ev = events.findByIdAndOwnerId(eventId, userId).orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        if (ev.getSeriesKey() == null) throw new BadRequestException("Esta reunião não se repete.");
        CalendarSeriesChoice.Key key = new CalendarSeriesChoice.Key(ev.getConnectionId(), ev.getSeriesKey());
        if (autoJoin == null) {
            seriesChoices.findById(key).ifPresent(seriesChoices::delete);
        } else {
            CalendarSeriesChoice choice = seriesChoices.findById(key)
                    .orElseGet(() -> new CalendarSeriesChoice(ev.getConnectionId(), ev.getSeriesKey(), autoJoin));
            choice.setAutoJoin(autoJoin);
            seriesChoices.save(choice);
        }
        AutoJoinRule rule = bots.ruleOf(userId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        ev.setSeriesAutoJoin(autoJoin);
        for (CalendarEvent date : events.findByConnectionIdAndSeriesKey(ev.getConnectionId(), ev.getSeriesKey())) {
            if (!date.getOwnerId().equals(userId)) continue;
            date.setSeriesAutoJoin(autoJoin);
            if (date.getEndsAt().isAfter(now)) bots.reconcile(date, rule, now);
        }
        return response(ev, rule, invites.availableFor(userId));
    }

    /** Id da série que sai na API: o mesmo em todas as datas, sem revelar o id do fornecedor. */
    static String seriesId(CalendarEvent ev) {
        if (ev.getSeriesKey() == null) return null;
        try {
            byte[] h = MessageDigest.getInstance("SHA-256")
                    .digest((ev.getConnectionId() + ":" + ev.getSeriesKey()).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOf(h, 12));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private CalendarEventResponse response(CalendarEvent ev, AutoJoinRule rule, boolean inviteOn) {
        MeetingPlatform p = ev.getPlatform();
        CalendarConnection conn = connections.findById(ev.getConnectionId()).orElse(null);
        Boolean botInvited = inviteOn && conn != null && canEditEvents(conn) ? ev.isBotInvited() : null;
        Optional<BotSessionResponse> session = bots.forEvent(ev.getId());
        int attendees = 0;
        try {
            attendees = json.readTree(ev.getAttendeesJson()).size();
        } catch (Exception ignored) {
            // lista inválida conta como vazia
        }
        return new CalendarEventResponse(ev.getPublicId(), conn == null ? null : conn.getProvider().path(), ev.getTitle(), ev.getStartsAt(), ev.getEndsAt(), p.name(), p.label(),
                ev.getMeetingUrl(), ev.isOrganizerSelf(), ev.isExternalGuests(), attendees, ev.getAutoJoin(),
                AutoJoinPolicy.shouldJoin(rule, ev.effectiveChoice(), ev), p.supported(),
                session.map(BotSessionResponse::id).orElse(null), session.map(BotSessionResponse::status).orElse(null),
                session.map(BotSessionResponse::detail).orElse(null), session.map(BotSessionResponse::meetingId).orElse(null),
                botInvited, seriesId(ev), ev.getSeriesAutoJoin());
    }

    // ---- tokens ----

    /** Cifra o token (AES-GCM). A agenda de demonstração não guarda segredo nenhum, então não precisa de chave. */
    private String seal(String token, long userId, CalendarType type) {
        return type == CalendarType.DEMO ? token : cipher.encrypt(token, context(userId, type));
    }

    private String accessToken(CalendarConnection c) {
        if (c.getProvider() == CalendarType.DEMO) return "demo-access";
        OffsetDateTime now = OffsetDateTime.now(clock);
        try {
            if (c.getTokenExpiresAt() != null && c.getTokenExpiresAt().isAfter(now.plusMinutes(2))) {
                return cipher.decrypt(c.getAccessTokenEnc(), context(c.getOwnerId(), c.getProvider()));
            }
            if (c.getRefreshTokenEnc() == null) throw new AccessRevokedException("Conecte a agenda de novo.");
            String refresh = cipher.decrypt(c.getRefreshTokenEnc(), context(c.getOwnerId(), c.getProvider()));
            Tokens t = providers.get(c.getProvider()).refresh(refresh);
            c.setTokens(seal(t.accessToken(), c.getOwnerId(), c.getProvider()),
                    t.refreshToken() == null ? null : seal(t.refreshToken(), c.getOwnerId(), c.getProvider()),
                    at(t.expiresAt()), t.scopes(), null);
            return t.accessToken();
        } catch (GeneralSecurityException e) {
            throw new AccessRevokedException("A conexão com a agenda precisa ser refeita.");
        }
    }

    /** Na subida, uma linha por agenda: disponível (com o endereço de retorno a cadastrar) ou o motivo. Nunca os valores. */
    @EventListener(ApplicationReadyEvent.class)
    public void logAvailability() {
        for (CalendarType t : List.of(CalendarType.GOOGLE, CalendarType.OUTLOOK)) {
            String reason = unavailableReason(t);
            if (reason == null) {
                log.info("Agenda {}: disponível (retorno OAuth {})", t.label(), callbackUrl(t));
            } else {
                log.info("Agenda {}: indisponível, {}", t.label(), reason);
            }
        }
    }

    /** Por que a agenda aparece como indisponível, ou null se está disponível. */
    String unavailableReason(CalendarType type) {
        CalendarProvider p = providers.get(type);
        if (p == null) return "sem integração neste servidor";
        if (!p.available()) {
            return type == CalendarType.OUTLOOK ? "faltam MS_OAUTH_CLIENT_ID e MS_OAUTH_CLIENT_SECRET"
                    : type == CalendarType.GOOGLE ? "faltam GOOGLE_OAUTH_CLIENT_ID e GOOGLE_OAUTH_CLIENT_SECRET"
                    : "desligada";
        }
        if (type != CalendarType.DEMO && !cipher.enabled()) {
            return "falta INTEGRATIONS_ENC_KEY válida (32 bytes em base64: openssl rand -base64 32)";
        }
        return null;
    }

    // ---- internos ----

    private boolean isAvailable(CalendarType type) {
        return unavailableReason(type) == null;
    }

    private CalendarProvider available(CalendarType type) {
        if (!isAvailable(type)) throw new IntegrationUnavailableException(type.label() + " está indisponível neste servidor.");
        return providers.get(type);
    }

    private static CalendarType type(String tipo) {
        return CalendarType.fromPath(tipo).orElseThrow(() -> new NotFoundException("Agenda não encontrada."));
    }

    private static OffsetDateTime at(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }

    private static String context(long userId, CalendarType type) {
        return userId + ":CAL:" + type.name();
    }

    private String callbackUrl(CalendarType type) {
        return apiUrl + "/api/calendar/" + type.path() + "/callback";
    }

    private String pushUrl(CalendarType type) {
        return apiUrl + "/api/public/calendar/" + (type == CalendarType.OUTLOOK ? "microsoft" : "google") + "/push";
    }

    private String returnUrl(CalendarType type, String status) {
        return appUrl + "/app/agenda?" + (type == null ? "" : "tipo=" + type.path() + "&") + "status=" + status;
    }

    private static String trimSlash(String url) {
        return url.replaceAll("/+$", "");
    }
}
