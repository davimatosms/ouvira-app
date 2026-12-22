package app.ouvira.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Nota ou texto basta; os dois vazios dá 400. */
public record FeedbackRequest(
        @Size(max = 2000, message = "O feedback pode ter até 2000 caracteres.")
        String text,
        @Min(value = 1, message = "A nota vai de 1 a 5.")
        @Max(value = 5, message = "A nota vai de 1 a 5.")
        Integer rating,
        /** Id público da reunião (UUID, #161); número ainda aceito na transição. */
        @Size(max = 64, message = "O id da reunião pode ter até 64 caracteres.")
        String meetingId,
        /** Chave curta da tela ("app", "/app/agenda/") ou da extensão ("extensao 0.3.0 · meet"). Nunca um endereço. */
        @Pattern(regexp = "\\s*(?:[a-z][a-z-]*|/app/?|/app/[a-z-]+/?|extensao [0-9A-Za-z.-]+ · [\\p{L} ]+)?\\s*",
                message = "O contexto precisa ser o nome curto de uma tela.")
        @Size(max = 100, message = "O contexto pode ter até 100 caracteres.")
        String context) {

    @AssertTrue(message = "Dê uma nota ou escreva seu feedback.")
    public boolean isPreenchido() {
        return rating != null || (text != null && !text.isBlank());
    }
}
