package app.ouvira.api.service;

import app.ouvira.api.dto.LiveNotesEvent;
import app.ouvira.api.dto.LiveSegmentEvent;
import app.ouvira.api.dto.MeetingStatusEvent;
import app.ouvira.api.model.Meeting;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * SSE simples: consulta o status a cada 2 s e fecha quando a reunião chega em DONE ou FAILED.
 * Enquanto a reunião está ao vivo, manda também cada trecho novo da transcrição ({@code live.segment}) e as notas
 * quando mudam ({@code live.notes}).
 */
@Service
public class MeetingEventsService {

    static final long POLL_SECONDS = 2;
    static final long TIMEOUT_MS = 30 * 60 * 1000L;

    private final MeetingService meetings;
    private final LiveTranscriptionService live;
    private final LiveNotesService notes;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "meeting-events");
        t.setDaemon(true);
        return t;
    });

    public MeetingEventsService(MeetingService meetings, LiveTranscriptionService live, LiveNotesService notes) {
        this.meetings = meetings;
        this.live = live;
        this.notes = notes;
    }

    SseEmitter newEmitter() {
        return new SseEmitter(TIMEOUT_MS);
    }

    /** Falha com 404 na hora se a reunião não for do usuário. */
    public SseEmitter subscribe(long userId, long meetingId) {
        MeetingStatusEvent first = meetings.status(userId, meetingId);
        SseEmitter emitter = newEmitter();
        AtomicReference<ScheduledFuture<?>> task = new AtomicReference<>();
        Runnable cancel = () -> {
            ScheduledFuture<?> f = task.get();
            if (f != null) f.cancel(false);
        };
        emitter.onCompletion(cancel);
        emitter.onTimeout(cancel);
        emitter.onError(e -> cancel.run());

        Runnable tick = new Runnable() {
            private MeetingStatusEvent last = null;
            private boolean firstRun = true;
            private long lastSegmentId = 0;
            private LiveNotesEvent lastNotes = null;
            private boolean lastPaused = false;

            @Override
            public void run() {
                try {
                    MeetingStatusEvent current = firstRun ? first : meetings.status(userId, meetingId);
                    firstRun = false;
                    if (!current.equals(last)) {
                        emitter.send(SseEmitter.event().name("status").data(current));
                        last = current;
                    }
                    if (LiveMeetingService.LIVE.equals(current.status())) {
                        for (LiveSegmentEvent seg : live.segmentsAfter(meetingId, lastSegmentId)) {
                            emitter.send(SseEmitter.event().name("live.segment").data(seg));
                            lastSegmentId = seg.id();
                        }
                        boolean paused = live.paused();
                        if (paused != lastPaused) {
                            emitter.send(SseEmitter.event().name("live.paused").data(Map.of("paused", paused)));
                            lastPaused = paused;
                        }
                        LiveNotesEvent n = notes.current(meetingId);
                        if (n != null && !n.equals(lastNotes)) {
                            emitter.send(SseEmitter.event().name("live.notes").data(n));
                            lastNotes = n;
                        }
                    }
                    if (Meeting.DONE.equals(current.status()) || Meeting.FAILED.equals(current.status())) {
                        cancel.run();
                        emitter.complete();
                    }
                } catch (IOException e) {
                    cancel.run();
                } catch (RuntimeException e) {
                    cancel.run();
                    emitter.completeWithError(e);
                }
            }
        };
        task.set(scheduler.scheduleWithFixedDelay(tick, 0, POLL_SECONDS, TimeUnit.SECONDS));
        return emitter;
    }

    @PreDestroy
    void shutdown() {
        scheduler.shutdownNow();
    }
}
