package app.ouvira.api.exception;

/** Quem é da equipe, mas não tem papel para a ação (ex.: membro apagando a equipe): 403. */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
