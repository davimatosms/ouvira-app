package app.ouvira.api.exception;

import app.ouvira.api.dto.ErrorResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Erros das integrações: 503 indisponível, 409 conexão vencida ou envio repetido, 429 limite do serviço, 400 destino inválido, 502 o resto. */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class IntegrationExceptionHandler {

    @ExceptionHandler(IntegrationUnavailableException.class)
    public ResponseEntity<ErrorResponse> unavailable(IntegrationUnavailableException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ErrorResponse.of(e.getMessage(), "INTEGRATION_UNAVAILABLE"));
    }

    @ExceptionHandler(ExportAlreadySentException.class)
    public ResponseEntity<ErrorResponse> alreadySent(ExportAlreadySentException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.of(e.getMessage(), "EXPORT_ALREADY_SENT"));
    }

    @ExceptionHandler(IntegrationProviderException.class)
    public ResponseEntity<ErrorResponse> provider(IntegrationProviderException e) {
        return switch (e.getKind()) {
            case AUTH -> ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.of(e.getMessage(), "INTEGRATION_RECONNECT"));
            case RATE_LIMIT -> ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(ErrorResponse.of(e.getMessage()));
            case BAD_TARGET -> ResponseEntity.badRequest().body(ErrorResponse.of(e.getMessage()));
            case FAILED -> ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(ErrorResponse.of(e.getMessage()));
        };
    }
}
