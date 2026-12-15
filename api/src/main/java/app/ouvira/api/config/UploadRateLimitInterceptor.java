package app.ouvira.api.config;

import app.ouvira.api.exception.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Limite de envios de áudio ({@code POST /api/meetings}) por usuário, em memória:
 * um teto por minuto e outro por hora, em janelas fixas. Acima do teto responde 429 com Retry-After.
 * Só conta o POST; a listagem (GET na mesma rota) passa direto.
 */
public class UploadRateLimitInterceptor implements HandlerInterceptor {

    private record Window(long slot, int count) {}

    private final int perMinute;
    private final int perHour;
    private final Clock clock;
    private final ConcurrentHashMap<String, Window> minutes = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Window> hours = new ConcurrentHashMap<>();

    public UploadRateLimitInterceptor(int perMinute, int perHour, Clock clock) {
        this.perMinute = perMinute;
        this.perHour = perHour;
        this.clock = clock;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) return true;
        String key = key(request);
        long now = clock.millis();
        long minute = now / 60_000;
        long hour = now / 3_600_000;

        // confere antes de contar, para um envio barrado não gastar a janela da hora
        Window h = hours.get(key);
        if (h != null && h.slot() == hour && h.count() >= perHour) {
            throw limited(3_600 - (now / 1000) % 3_600);
        }
        Window m = minutes.get(key);
        if (m != null && m.slot() == minute && m.count() >= perMinute) {
            throw limited(60 - (now / 1000) % 60);
        }
        prune(minutes, minute);
        prune(hours, hour);
        minutes.merge(key, new Window(minute, 1), (old, fresh) -> old.slot() == minute ? new Window(minute, old.count() + 1) : fresh);
        hours.merge(key, new Window(hour, 1), (old, fresh) -> old.slot() == hour ? new Window(hour, old.count() + 1) : fresh);
        return true;
    }

    private static TooManyRequestsException limited(long retryAfterSec) {
        return new TooManyRequestsException(
                "Você enviou muitos áudios em pouco tempo. Espere um pouco e tente de novo.", Math.max(1, retryAfterSec));
    }

    private static void prune(ConcurrentHashMap<String, Window> map, long slot) {
        if (map.size() > 10_000) map.entrySet().removeIf(e -> e.getValue().slot() < slot);
    }

    private static String key(HttpServletRequest request) {
        var p = request.getUserPrincipal();
        return p != null ? "u:" + p.getName() : "ip:" + request.getRemoteAddr();
    }
}
