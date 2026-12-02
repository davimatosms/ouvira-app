package app.ouvira.api.exception;

import org.springframework.http.HttpStatus;

/** Erros da rota pública do link, com código estável do contrato. */
public class ShareLinkException extends RuntimeException {

    public static final String EXPIRED = "SHARE_EXPIRED";
    public static final String NOT_FOUND = "SHARE_NOT_FOUND";
    public static final String RATE_LIMITED = "SHARE_RATE_LIMITED";

    private final HttpStatus status;
    private final String code;

    private ShareLinkException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ShareLinkException expired() {
        return new ShareLinkException(HttpStatus.GONE, EXPIRED, "Este link expirou. Peça um novo a quem compartilhou.");
    }

    public static ShareLinkException notFound() {
        return new ShareLinkException(HttpStatus.NOT_FOUND, NOT_FOUND, "Link não encontrado. Ele pode ter sido revogado.");
    }

    public static ShareLinkException rateLimited() {
        return new ShareLinkException(HttpStatus.TOO_MANY_REQUESTS, RATE_LIMITED, "Muitos acessos. Espere um minuto e tente de novo.");
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}
