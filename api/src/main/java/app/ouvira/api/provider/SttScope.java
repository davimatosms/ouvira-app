package app.ouvira.api.provider;

import java.util.function.Supplier;

/** De qual reunião é o áudio que a thread atual está transcrevendo: o cache de pedaços é separado e apagado por ela. */
public final class SttScope {

    private static final ThreadLocal<Long> MEETING = new ThreadLocal<>();

    private static final ThreadLocal<Boolean> LIVE = new ThreadLocal<>();

    private SttScope() {}

    /** Como {@link #of}, para a transcrição ao vivo: ela usa o modelo reserva primeiro. */
    public static <T> T live(long meetingId, Supplier<T> call) {
        LIVE.set(true);
        try {
            return of(meetingId, call);
        } finally {
            LIVE.remove();
        }
    }

    static boolean isLive() {
        return Boolean.TRUE.equals(LIVE.get());
    }

    public static <T> T of(long meetingId, Supplier<T> call) {
        Long before = MEETING.get();
        MEETING.set(meetingId);
        try {
            return call.get();
        } finally {
            MEETING.set(before);
        }
    }

    static Long meeting() {
        return MEETING.get();
    }
}
