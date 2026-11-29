package app.ouvira.api.dto;

public record ErrorResponse(String status, String message) {
    public static ErrorResponse of(String message) {
        return new ErrorResponse("erro", message);
    }
}
