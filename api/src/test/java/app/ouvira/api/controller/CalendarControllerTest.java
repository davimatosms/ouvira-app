package app.ouvira.api.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.ouvira.api.config.WebConfig;
import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.config.security.SecurityConfig;
import app.ouvira.api.dto.CalendarConnectionResponse;
import app.ouvira.api.dto.CalendarEventResponse;
import app.ouvira.api.dto.ConnectUrlResponse;
import app.ouvira.api.exception.ApiExceptionHandler;
import app.ouvira.api.exception.IntegrationExceptionHandler;
import app.ouvira.api.exception.MeetingExceptionHandler;
import app.ouvira.api.service.CalendarService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(CalendarController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, MeetingExceptionHandler.class, IntegrationExceptionHandler.class, SecurityConfig.class})
class CalendarControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean CalendarService calendars;
    @MockitoBean app.ouvira.api.service.PublicIds ids;

    private static final String EVENTO = "00000000-0000-4000-8000-000000000005";

    private static RequestPostProcessor ana() {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of()));
    }

    private static CalendarEventResponse event(boolean willJoin, String status) {
        return new CalendarEventResponse(java.util.UUID.fromString(EVENTO), "google", "Daily", OffsetDateTime.parse("2026-12-08T10:00:00Z"),
                OffsetDateTime.parse("2026-12-08T10:30:00Z"), "MEET", "Google Meet", "https://meet.google.com/abc-defg-hij",
                true, false, 3, null, willJoin, true, java.util.UUID.fromString("00000000-0000-4000-8000-000000000009"), status, null, null, null,
                "serie-1", null);
    }

    @Test
    void rotasExigemLoginMenosOCallbackEOsAvisos() throws Exception {
        mvc.perform(get("/api/calendar/connections")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/calendar/events")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/calendar/events/5").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/calendar/google")).andExpect(status().isUnauthorized());
        when(calendars.handleCallback("google", "c", "s", null)).thenReturn("https://app/app/agenda?tipo=google&status=ok");
        mvc.perform(get("/api/calendar/google/callback").param("code", "c").param("state", "s"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://app/app/agenda?tipo=google&status=ok"));
        mvc.perform(post("/api/public/calendar/google/push").header("X-Goog-Channel-ID", "c1")).andExpect(status().isOk());
    }

    @Test
    void listaAsAgendasEDevolveAUrlDeConexao() throws Exception {
        when(calendars.list(1L)).thenReturn(List.of(new CalendarConnectionResponse("google", "Google Calendar", true, true, "ana@x.com", null, false, false, null)));
        mvc.perform(get("/api/calendar/connections").with(ana()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].accountEmail").value("ana@x.com"));
        when(calendars.connectUrl(1L, "google")).thenReturn(new ConnectUrlResponse("https://accounts.google.com/x"));
        mvc.perform(get("/api/calendar/google/connect").with(ana()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.url").value("https://accounts.google.com/x"));
        mvc.perform(delete("/api/calendar/google").with(ana())).andExpect(status().isNoContent());
        verify(calendars).disconnect(1L, "google");
    }

    @Test
    void listaAsProximasReunioesComOEstadoDoRobo() throws Exception {
        when(calendars.upcoming(1L)).thenReturn(List.of(event(true, "AGENDADO")));
        mvc.perform(get("/api/calendar/events").with(ana()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].platformLabel").value("Google Meet"))
                .andExpect(jsonPath("$[0].willJoin").value(true))
                .andExpect(jsonPath("$[0].botStatus").value("AGENDADO"));
    }

    @Test
    void alternaOEventoComTrueFalseOuNull() throws Exception {
        when(ids.calendarEvent(EVENTO)).thenReturn(5L);
        when(calendars.toggle(1L, 5L, false)).thenReturn(event(false, null));
        mvc.perform(patch("/api/calendar/events/" + EVENTO).with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"autoJoin\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.willJoin").value(false));
        when(calendars.toggle(1L, 5L, null)).thenReturn(event(true, null));
        mvc.perform(patch("/api/calendar/events/" + EVENTO).with(ana()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.willJoin").value(true)).andExpect(jsonPath("$.id").value(EVENTO));
    }

    @Test
    void escolhaDaSerieInteira() throws Exception {
        mvc.perform(patch("/api/calendar/events/" + EVENTO + "/series").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        when(ids.calendarEvent(EVENTO)).thenReturn(5L);
        when(calendars.toggleSeries(1L, 5L, false)).thenReturn(event(false, null));
        mvc.perform(patch("/api/calendar/events/" + EVENTO + "/series").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"autoJoin\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.seriesId").value("serie-1")).andExpect(jsonPath("$.willJoin").value(false));
        when(calendars.toggleSeries(1L, 5L, true)).thenThrow(new app.ouvira.api.exception.BadRequestException("Esta reunião não se repete."));
        mvc.perform(patch("/api/calendar/events/" + EVENTO + "/series").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{\"autoJoin\":true}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Esta reunião não se repete."));
    }

    @Test
    void avisoDaMicrosoftDevolveOTokenDeValidacaoEmTextoPuro() throws Exception {
        mvc.perform(post("/api/public/calendar/microsoft/push").param("validationToken", "abc 123").contentType(MediaType.TEXT_PLAIN))
                .andExpect(status().isOk())
                .andExpect(content().string("abc 123"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN));
        mvc.perform(post("/api/public/calendar/microsoft/push").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":[{\"subscriptionId\":\"s1\",\"clientState\":\"st\"}]}"))
                .andExpect(status().isAccepted());
        verify(calendars).handleMicrosoftPush(List.of(Map.of("subscriptionId", "s1", "clientState", "st")));
    }
}
