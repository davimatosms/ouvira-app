package app.ouvira.api.service;

import app.ouvira.api.dto.McpInfoResponse;
import app.ouvira.api.dto.McpTokenResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.McpToken;
import app.ouvira.api.repository.McpTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tokens pessoais do servidor MCP ({@code ouv_...}). O token aparece uma vez, na criação; no banco fica só o
 * SHA-256 (o token tem 256 bits aleatórios, então um hash simples basta). OAuth 2.1 fica para uma etapa futura.
 */
@Service
public class McpTokenService {

    public static final String PREFIX = "ouv_";
    static final int MAX_TOKENS = 10;
    private static final Duration TOUCH_EVERY = Duration.ofMinutes(5);

    private final McpTokenRepository tokens;
    private final Clock clock;
    private final String serverUrl;
    private final SecureRandom random = new SecureRandom();

    public McpTokenService(McpTokenRepository tokens, Clock clock,
                           @Value("${ouvira.integrations.public-api-url:http://localhost:8080}") String apiUrl) {
        this.tokens = tokens;
        this.clock = clock;
        this.serverUrl = (apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl) + "/mcp";
    }

    @Transactional(readOnly = true)
    public McpInfoResponse info(long userId) {
        return new McpInfoResponse(serverUrl,
                tokens.findByOwnerIdAndRevokedAtIsNullOrderByIdDesc(userId).stream().map(t -> toResponse(t, null)).toList());
    }

    @Transactional
    public McpTokenResponse create(long userId, String name) {
        if (tokens.countByOwnerIdAndRevokedAtIsNull(userId) >= MAX_TOKENS) {
            throw new BadRequestException("Você já tem " + MAX_TOKENS + " tokens ativos. Revogue um para criar outro.");
        }
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String token = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        McpToken saved = tokens.save(new McpToken(userId, name.trim(), hash(token), token.substring(0, PREFIX.length() + 4)));
        return toResponse(saved, token);
    }

    @Transactional
    public void revoke(long userId, long id) {
        McpToken t = tokens.findByIdAndOwnerId(id, userId)
                .filter(x -> !x.isRevoked())
                .orElseThrow(() -> new NotFoundException("Token não encontrado."));
        t.revoke();
    }

    /** Dono do token, se ele existe e não foi revogado. Marca o último uso (no máximo a cada 5 min). */
    @Transactional
    public Optional<Long> authenticate(String rawToken) {
        if (rawToken == null || !rawToken.startsWith(PREFIX) || rawToken.length() > 200) return Optional.empty();
        return tokens.findByTokenHashAndRevokedAtIsNull(hash(rawToken)).map(t -> {
            OffsetDateTime now = OffsetDateTime.now(clock);
            if (t.getLastUsedAt() == null || t.getLastUsedAt().isBefore(now.minus(TOUCH_EVERY))) t.setLastUsedAt(now);
            return t.getOwnerId();
        });
    }

    public static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível.", e);
        }
    }

    private static McpTokenResponse toResponse(McpToken t, String token) {
        return new McpTokenResponse(t.getPublicId(), t.getName(), t.getPrefix(), t.getCreatedAt(), t.getLastUsedAt(), token);
    }
}
