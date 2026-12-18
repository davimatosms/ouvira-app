package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.CalendarConnectionResponse;
import app.ouvira.api.dto.CalendarEventResponse;
import app.ouvira.api.dto.BotInviteRequest;
import app.ouvira.api.dto.ConnectUrlResponse;
import app.ouvira.api.dto.EventToggleRequest;
import app.ouvira.api.service.CalendarService;
import app.ouvira.api.service.PublicIds;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Agenda (Google Calendar, Outlook): conectar, listar as próximas reuniões e escolher em quais o robô entra. */
@RestController
public class CalendarController {

    private final CalendarService calendars;
    private final PublicIds ids;
    private final ObjectMapper json;

    public CalendarController(CalendarService calendars, ObjectMapper json, PublicIds ids) {
        this.ids = ids;
        this.calendars = calendars;
        this.json = json;
    }

    @GetMapping("/api/calendar/connections")
    public List<CalendarConnectionResponse> connections(@AuthenticationPrincipal AuthUser user) {
        return calendars.list(user.id());
    }

    @GetMapping("/api/calendar/{tipo}/connect")
    public ConnectUrlResponse connect(@AuthenticationPrincipal AuthUser user, @PathVariable String tipo) {
        return calendars.connectUrl(user.id(), tipo);
    }

    /** Volta do OAuth: público (vem do navegador, sem JWT); o usuário vem do state assinado. */
    @GetMapping("/api/calendar/{tipo}/callback")
    public ResponseEntity<Void> callback(@PathVariable String tipo, @RequestParam(required = false) String code,
                                         @RequestParam(required = false) String state, @RequestParam(required = false) String error) {
        String target = calendars.handleCallback(tipo, code, state, error);
        return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, URI.create(target).toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    @DeleteMapping("/api/calendar/{tipo}")
    public ResponseEntity<Void> disconnect(@AuthenticationPrincipal AuthUser user, @PathVariable String tipo) {
        calendars.disconnect(user.id(), tipo);
        return ResponseEntity.noContent().build();
    }

    /** "Atualizar agora": não espera o próximo ciclo de sincronização. */
    @PostMapping("/api/calendar/sync")
    public List<CalendarEventResponse> sync(@AuthenticationPrincipal AuthUser user) {
        calendars.syncMine(user.id());
        return calendars.upcoming(user.id());
    }

    @GetMapping("/api/calendar/events")
    public List<CalendarEventResponse> events(@AuthenticationPrincipal AuthUser user) {
        return calendars.upcoming(user.id());
    }

    @PatchMapping("/api/calendar/events/{id}")
    public CalendarEventResponse toggle(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                        @Valid @RequestBody EventToggleRequest request) {
        return calendars.toggle(user.id(), ids.calendarEvent(rawId), request.autoJoin());
    }

    /** "Pôr o robô no convite" (#472): muda a lista de convidados do evento na agenda da pessoa, sem avisar ninguém. */
    @PutMapping("/api/calendar/events/{id}/bot-invite")
    public CalendarEventResponse inviteBot(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                           @Valid @RequestBody BotInviteRequest request) {
        return calendars.inviteBot(user.id(), ids.calendarEvent(rawId), request.invited());
    }

    /** Reunião que se repete (#422): a escolha vale para todas as datas da série. {@code id} é o de qualquer data. */
    @PatchMapping("/api/calendar/events/{id}/series")
    public CalendarEventResponse toggleSeries(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                                              @Valid @RequestBody EventToggleRequest request) {
        return calendars.toggleSeries(user.id(), ids.calendarEvent(rawId), request.autoJoin());
    }

    // ---- avisos em tempo real (públicos; a validação é o token do canal) ----

    @PostMapping("/api/public/calendar/google/push")
    public ResponseEntity<Void> googlePush(@RequestHeader(value = "X-Goog-Channel-ID", required = false) String channelId,
                                           @RequestHeader(value = "X-Goog-Channel-Token", required = false) String token,
                                           @RequestHeader(value = "X-Goog-Resource-State", required = false) String state) {
        calendars.handleGooglePush(channelId, token, state);
        return ResponseEntity.ok().build();
    }

    /** A Microsoft primeiro confere o endereço mandando {@code validationToken}; é preciso devolvê-lo em texto puro. */
    @PostMapping("/api/public/calendar/microsoft/push")
    public ResponseEntity<String> microsoftPush(@RequestParam(required = false) String validationToken,
                                                @RequestBody(required = false) String body) {
        if (validationToken != null) {
            return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).body(validationToken);
        }
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            JsonNode value = body == null || body.isBlank() ? null : json.readTree(body).path("value");
            if (value != null && value.isArray()) {
                for (JsonNode n : value) {
                    items.add(Map.of("subscriptionId", n.path("subscriptionId").asText(""), "clientState", n.path("clientState").asText("")));
                }
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
        calendars.handleMicrosoftPush(items);
        return ResponseEntity.accepted().build();
    }
}
