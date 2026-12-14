package app.ouvira.api.exception;

/** A reunião já foi enviada com o mesmo conteúdo para o mesmo destino e o pedido não confirmou o reenvio (409). */
public class ExportAlreadySentException extends RuntimeException {
    public ExportAlreadySentException(String message) {
        super(message);
    }
}
