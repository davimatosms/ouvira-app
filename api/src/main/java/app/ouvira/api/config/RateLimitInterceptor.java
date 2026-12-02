package app.ouvira.api.config;

import app.ouvira.api.exception.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.web.servlet.HandlerInterceptor;

/** Rate limit simples em memória, por IP, em janela fixa de 1 minuto. */
public class RateLimitInterceptor implements HandlerInterceptor {

    private record Window(long minute, int count) {}

    private final int limitPerMinute;
    private final Clock clock;
    private final Supplier<? extends RuntimeException> onLimit;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitInterceptor(int limitPerMinute, Clock clock) {
        this(limitPerMinute, clock, TooManyRequestsException::new);
    }

    /** {@code onLimit} cria o erro lançado ao passar do limite (ex.: com código estável do contrato). */
    public RateLimitInterceptor(int limitPerMinute, Clock clock, Supplier<? extends RuntimeException> onLimit) {
        this.limitPerMinute = limitPerMinute;
        this.clock = clock;
        this.onLimit = onLimit;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        long minute = clock.millis() / 60_000;
        if (windows.size() > 10_000) windows.entrySet().removeIf(e -> e.getValue().minute() < minute);
        Window w = windows.merge(request.getRemoteAddr(), new Window(minute, 1),
                (old, fresh) -> old.minute() == minute ? new Window(minute, old.count() + 1) : fresh);
        if (w.count() > limitPerMinute) throw onLimit.get();
        return true;
    }
}
