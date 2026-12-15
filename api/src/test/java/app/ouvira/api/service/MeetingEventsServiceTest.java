package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.LiveNotesEvent;
import app.ouvira.api.dto.LiveSegmentEvent;
import app.ouvira.api.dto.MeetingStatusEvent;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class MeetingEventsServiceTest {

    MeetingService meetings = mock(MeetingService.class);
    LiveTranscriptionService live = mock(LiveTranscriptionService.class);
    LiveNotesService notes = mock(LiveNotesService.class);
    List<String> enviados = new CopyOnWriteArrayList<>();

    /** Guarda o nome de cada evento enviado (o primeiro "data:" de cada um). */
    MeetingEventsService service = new MeetingEventsService(meetings, live, notes) {
        @Override
        SseEmitter newEmitter() {
            return new SseEmitter(1000L) {
                @Override
                public void send(SseEventBuilder builder) {
                    String raw = builder.build().iterator().next().getData().toString();
                    enviados.add(raw.substring(raw.indexOf("event:") + 6, raw.indexOf('\n', raw.indexOf("event:"))));
                }
            };
        }
    };

    @Test
    void reuniaoAoVivoMandaCadaTrechoNovoUmaVez() throws Exception {
        when(meetings.status(1L, 9L)).thenReturn(new MeetingStatusEvent("LIVE", null, 0));
        when(live.segmentsAfter(9L, 0L)).thenReturn(List.of(new LiveSegmentEvent(3, 0, 12_000, "um"),
                new LiveSegmentEvent(4, 12_000, 30_000, "dois")));
        when(live.segmentsAfter(eq(9L), eq(4L))).thenReturn(List.of());

        service.subscribe(1L, 9L);
        verify(live, timeout(TimeUnit.SECONDS.toMillis(6)).atLeast(2)).segmentsAfter(eq(9L), anyLong());
        service.shutdown();

        assertEquals(List.of("status", "live.segment", "live.segment"), enviados);
        verify(live, atLeastOnce()).segmentsAfter(9L, 4L);
    }

    @Test
    void reuniaoNormalNaoProcuraTrechosAoVivo() throws Exception {
        when(meetings.status(1L, 9L)).thenReturn(new MeetingStatusEvent("DONE", "DONE", 100));
        service.subscribe(1L, 9L);
        Thread.sleep(300);
        service.shutdown();
        assertEquals(List.of("status"), enviados);
        verifyNoInteractions(live);
    }

    @Test
    void notasAoVivoSaoMandadasSoQuandoMudam() throws Exception {
        OffsetDateTime t = OffsetDateTime.parse("2026-12-15T12:00:00Z");
        when(meetings.status(1L, 9L)).thenReturn(new MeetingStatusEvent("LIVE", null, 0));
        when(live.segmentsAfter(eq(9L), anyLong())).thenReturn(List.of());
        when(notes.current(9L)).thenReturn(new LiveNotesEvent("- tópico", t));

        service.subscribe(1L, 9L);
        verify(notes, timeout(TimeUnit.SECONDS.toMillis(6)).atLeast(2)).current(9L);
        service.shutdown();

        assertEquals(List.of("status", "live.notes"), enviados);
    }
}
