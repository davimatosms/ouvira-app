package app.ouvira.api.config.security;

import app.ouvira.api.repository.AppUserRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Versão da sessão de cada usuário (#174, "sair de todos os dispositivos"). O JWT leva a versão de quando
 * foi emitido (claim {@code ver}); se a versão do usuário subiu, ou a conta não existe mais, o token deixa de valer.
 * Guarda a versão lida por {@link #TTL_MS} para não ir ao banco a cada requisição; quem sobe a versão
 * nesta instância limpa a memória na hora.
 */
@Component
public class TokenVersions {

    static final String CLAIM = "ver";
    static final long TTL_MS = 30_000;

    private record Cached(Optional<Integer> version, long loadedAt) {}

    private final AppUserRepository users;
    private final Clock clock;
    private final ConcurrentHashMap<Long, Cached> cache = new ConcurrentHashMap<>();

    public TokenVersions(AppUserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    /** O token com esta versão ainda vale para o usuário? */
    public boolean isCurrent(long userId, int tokenVersion) {
        long now = clock.millis();
        Cached c = cache.get(userId);
        if (c == null || now - c.loadedAt() > TTL_MS) {
            if (cache.size() > 10_000) cache.entrySet().removeIf(e -> now - e.getValue().loadedAt() > TTL_MS);
            c = new Cached(users.findTokenVersion(userId), now);
            cache.put(userId, c);
        }
        return c.version().map(v -> v == tokenVersion).orElse(false);
    }

    /** Encerra todas as sessões do usuário. */
    @Transactional
    public void bump(long userId) {
        users.bumpTokenVersion(userId);
        forget(userId);
    }

    /** A conta foi apagada ou mudou: esquece o que estava guardado. */
    public void forget(long userId) {
        cache.remove(userId);
        // uma requisição no meio da transação pode ter lido o valor antigo: limpa de novo depois do commit
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.remove(userId);
                }
            });
        }
    }

    /** Esquece tudo o que estava guardado (os testes de integração recriam usuários com os mesmos ids). */
    public void clear() {
        cache.clear();
    }
}
