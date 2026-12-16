package app.ouvira.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FeedbackRequest(
        @NotBlank(message = "Escreva seu feedback.")
        @Size(max = 2000, message = "O feedback pode ter até 2000 caracteres.")
        String text,
        @Min(value = 1, message = "A nota vai de 1 a 5.")
        @Max(value = 5, message = "A nota vai de 1 a 5.")
        Integer rating,
        /** Id público da reunião (UUID, #161); número ainda aceito na transição. */
        @Size(max = 64, message = "O id da reunião pode ter até 64 caracteres.")
        String meetingId,
        @Size(max = 100, message = "O contexto pode ter até 100 caracteres.")
        String context) {}
