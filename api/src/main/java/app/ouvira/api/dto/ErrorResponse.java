package app.ouvira.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Corpo de erro. {@code code} só vem nos erros com código estável (ex.: convites do beta). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String status, String message, String code) {
    public static ErrorResponse of(String message) {
        return new ErrorResponse("erro", message, null);
    }

    public static ErrorResponse of(String message, String code) {
        return new ErrorResponse("erro", message, code);
    }
}
