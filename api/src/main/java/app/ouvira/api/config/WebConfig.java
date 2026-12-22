package app.ouvira.api.config;

import app.ouvira.api.controller.McpController;
import app.ouvira.api.exception.ShareLinkException;
import app.ouvira.api.service.McpTokenService;
import app.ouvira.api.exception.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS: origens em {@code ouvira.cors-origins} (CORS_ORIGINS, separadas por vírgula).
 * Aceita padrões com {@code *}, como {@code https://*.ouvira.pages.dev} (previews do Cloudflare Pages).
 * A extensão do Chrome precisa entrar na lista como {@code chrome-extension://<id>}.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String[] corsOrigins;
    private final int waitlistLimit;
    private final int publicShareLimit;
    private final int feedbackLimit;
    private final int askLimit;
    private final int mcpLimit;
    private final int mcpIpLimit;
    private final int loginStartLimit;
    private final int loginVerifyLimit;
    private final int loginGoogleLimit;
    private final int liveChunkLimit;
    private final int uploadPerMinute;
    private final int uploadPerHour;
    private final int participantEmailLimit;

    public WebConfig(@Value("${ouvira.cors-origins}") String[] corsOrigins,
                     @Value("${ouvira.waitlist.rate-limit-per-minute:5}") int waitlistLimit,
                     @Value("${ouvira.share.rate-limit-per-minute:30}") int publicShareLimit,
                     @Value("${ouvira.feedback.rate-limit-per-minute:10}") int feedbackLimit,
                     @Value("${ouvira.ask.rate-limit-per-minute:6}") int askLimit,
                     @Value("${ouvira.mcp.rate-limit-per-minute:60}") int mcpLimit,
                     @Value("${ouvira.mcp.ip-rate-limit-per-minute:300}") int mcpIpLimit,
                     @Value("${ouvira.auth.rate-limit.email-start-per-minute:5}") int loginStartLimit,
                     @Value("${ouvira.auth.rate-limit.email-verify-per-minute:10}") int loginVerifyLimit,
                     @Value("${ouvira.auth.rate-limit.google-per-minute:10}") int loginGoogleLimit,
                     @Value("${ouvira.live.chunk-rate-limit-per-minute:60}") int liveChunkLimit,
                     @Value("${ouvira.upload.rate-limit-per-minute:5}") int uploadPerMinute,
                     @Value("${ouvira.upload.rate-limit-per-hour:30}") int uploadPerHour,
                     @Value("${ouvira.participant-email.rate-limit-per-minute:3}") int participantEmailLimit) {
        this.corsOrigins = corsOrigins;
        this.waitlistLimit = waitlistLimit;
        this.publicShareLimit = publicShareLimit;
        this.feedbackLimit = feedbackLimit;
        this.askLimit = askLimit;
        this.mcpLimit = mcpLimit;
        this.mcpIpLimit = mcpIpLimit;
        this.loginStartLimit = loginStartLimit;
        this.loginVerifyLimit = loginVerifyLimit;
        this.loginGoogleLimit = loginGoogleLimit;
        this.liveChunkLimit = liveChunkLimit;
        this.uploadPerMinute = uploadPerMinute;
        this.uploadPerHour = uploadPerHour;
        this.participantEmailLimit = participantEmailLimit;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(corsOrigins)
                .allowedMethods("GET", "POST", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type", RequestIdFilter.HEADER)
                // Retry-After: a extensão lê o tempo de espera do 429 do envio (#185).
                .exposedHeaders(RequestIdFilter.HEADER, app.ouvira.api.controller.MeetingController.NEXT_CURSOR, "Retry-After")
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RateLimitInterceptor(waitlistLimit, Clock.systemUTC()))
                .addPathPatterns("/api/waitlist");
        registry.addInterceptor(new RateLimitInterceptor(publicShareLimit, Clock.systemUTC(), ShareLinkException::rateLimited))
                .addPathPatterns("/api/public/share/**", "/api/public/transcricao/**");
        // por usuário (o interceptor roda depois da segurança, então o principal já existe)
        registry.addInterceptor(new RateLimitInterceptor(feedbackLimit, Clock.systemUTC(), WebConfig::userOrIp, TooManyRequestsException::new))
                .addPathPatterns("/api/feedback");
        // contagem à parte: a tela pede sozinha e não pode gastar os envios da pessoa
        registry.addInterceptor(new RateLimitInterceptor(feedbackLimit, Clock.systemUTC(), WebConfig::userOrIp, TooManyRequestsException::new))
                .addPathPatterns("/api/feedback/prompt");
        // Perguntar gasta a cota da Groq, que é de todos: limite por usuário
        registry.addInterceptor(new RateLimitInterceptor(askLimit, Clock.systemUTC(), WebConfig::userOrIp, TooManyRequestsException::new))
                .addPathPatterns("/api/ask");
        // MCP: limite por token (o cliente de IA pode chamar em rajada) e, mais folgado, por IP contra chute de token
        registry.addInterceptor(new RateLimitInterceptor(mcpLimit, Clock.systemUTC(), WebConfig::tokenKey, TooManyRequestsException::new))
                .addPathPatterns("/mcp");
        registry.addInterceptor(new RateLimitInterceptor(mcpIpLimit, Clock.systemUTC(), r -> "ip:" + r.getRemoteAddr(), TooManyRequestsException::new))
                .addPathPatterns("/mcp");
        // manda e-mail a terceiros (#503): poucos envios por minuto, por usuário
        registry.addInterceptor(new RateLimitInterceptor(participantEmailLimit, Clock.systemUTC(), WebConfig::userOrIp, TooManyRequestsException::new))
                .addPathPatterns("/api/meetings/*/participant-email/send");
        // Login: limite por IP, além do limite por e-mail do LoginCodeService (contra chute de código e envio em massa)
        registry.addInterceptor(new RateLimitInterceptor(loginStartLimit, Clock.systemUTC(), WebConfig::ipKey, TooManyRequestsException::new))
                .addPathPatterns("/api/auth/email/start");
        registry.addInterceptor(new RateLimitInterceptor(loginVerifyLimit, Clock.systemUTC(), WebConfig::ipKey, TooManyRequestsException::new))
                .addPathPatterns("/api/auth/email/verify");
        registry.addInterceptor(new RateLimitInterceptor(loginGoogleLimit, Clock.systemUTC(), WebConfig::ipKey, TooManyRequestsException::new))
                .addPathPatterns("/api/auth/google");
        // Reunião ao vivo: trechos a cada poucos segundos; o limite segura cliente em loop (por usuário)
        registry.addInterceptor(new RateLimitInterceptor(liveChunkLimit, Clock.systemUTC(), WebConfig::userOrIp, TooManyRequestsException::new))
                .addPathPatterns("/api/meetings/*/live/chunks");
        // Envio de áudio: cada um ocupa disco e a cota da Groq; limite por usuário, por minuto e por hora
        registry.addInterceptor(new UploadRateLimitInterceptor(uploadPerMinute, uploadPerHour, Clock.systemUTC()))
                .addPathPatterns("/api/meetings");
    }

    private static String ipKey(HttpServletRequest request) {
        return "ip:" + request.getRemoteAddr();
    }

    /** Chave do limite do MCP: o hash do token enviado (nunca o token em si). */
    private static String tokenKey(HttpServletRequest request) {
        String token = McpController.bearer(request.getHeader("Authorization"));
        return token == null ? "ip:" + request.getRemoteAddr() : "t:" + McpTokenService.hash(token);
    }

    private static String userOrIp(HttpServletRequest request) {
        var p = request.getUserPrincipal();
        return p != null ? "u:" + p.getName() : "ip:" + request.getRemoteAddr();
    }
}
