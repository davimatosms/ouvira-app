package app.ouvira.api.dto;

/** Resposta simples: {"status":"ok"}. Erros usam {@link ErrorResponse}. */
public record StatusResponse(String status) {
    public static StatusResponse ok() {
        return new StatusResponse("ok");
    }
}
