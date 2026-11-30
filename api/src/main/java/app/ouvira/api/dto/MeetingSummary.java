package app.ouvira.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Resultado do resumo de uma reunião: texto em markdown, decisões e tarefas. */
public record MeetingSummary(
        @NotBlank @Size(max = 6000) String summaryMd,
        @NotNull @Size(max = 8) List<@NotBlank @Size(max = 500) String> decisions,
        @NotNull @Valid List<@Valid Task> tasks) {

    public record Task(
            @NotBlank @Size(max = 500) String text,
            @Size(max = 120) String owner,
            @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String due,
            @PositiveOrZero Integer startSec) {}
}
