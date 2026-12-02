package app.ouvira.api.dto;

/** Erro da rota pública de compartilhamento: {@code code} é estável (SHARE_EXPIRED, SHARE_NOT_FOUND...). */
public record ShareErrorResponse(String status, String code, String message) {
    public static ShareErrorResponse of(String code, String message) {
        return new ShareErrorResponse("erro", code, message);
    }
}
