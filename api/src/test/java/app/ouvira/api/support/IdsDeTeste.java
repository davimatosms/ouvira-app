package app.ouvira.api.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Ids públicos nos testes de controller (#161): {@code u(42)} é o UUID que os repositórios simulados
 * traduzem para o id interno 42. Assim as rotas usam UUID e os serviços simulados continuam com números.
 */
public final class IdsDeTeste {

    private IdsDeTeste() {}

    public static String u(long id) {
        return new UUID(0L, id).toString();
    }

    /** Faz {@code findIdByPublicId} do repositório simulado devolver o número de {@link #u(long)}. */
    @SuppressWarnings("unchecked")
    public static <R> void traduz(R repo, Function<R, Function<UUID, Optional<Long>>> metodo) {
        Function<UUID, Optional<Long>> f = metodo.apply(lenient().doAnswer(inv -> {
            UUID id = inv.getArgument(0);
            return id.getMostSignificantBits() == 0L ? Optional.of(id.getLeastSignificantBits()) : Optional.empty();
        }).when(repo));
        f.apply(any(UUID.class));
    }
}
