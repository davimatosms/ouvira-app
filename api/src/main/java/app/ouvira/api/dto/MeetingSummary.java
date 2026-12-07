package app.ouvira.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Resultado do resumo de uma reunião: texto em markdown, decisões, tarefas, tópicos (início e fim em
 * segundos) e perguntas em aberto e sentimento. Tópicos, perguntas e sentimento são opcionais no JSON do modelo.
 */
public record MeetingSummary(
        @NotBlank @Size(max = 6000) String summaryMd,
        @NotNull @Size(max = 8) List<@NotBlank @Size(max = 500) String> decisions,
        @NotNull @Valid List<@Valid Task> tasks,
        @Valid List<@Valid Topic> topics,
        @Size(max = 8) List<@NotBlank @Size(max = 500) String> openQuestions,
        MeetingSentiment sentiment) {

    public MeetingSummary {
        topics = topics == null ? List.of() : topics;
        openQuestions = openQuestions == null ? List.of() : openQuestions;
    }

    public MeetingSummary(String summaryMd, List<String> decisions, List<Task> tasks) {
        this(summaryMd, decisions, tasks, List.of(), List.of(), null);
    }

    public MeetingSummary(String summaryMd, List<String> decisions, List<Task> tasks, List<Topic> topics,
                          List<String> openQuestions) {
        this(summaryMd, decisions, tasks, topics, openQuestions, null);
    }

    public record Topic(
            @NotBlank @Size(max = 120) String title,
            @NotNull @PositiveOrZero Integer startSec,
            @NotNull @PositiveOrZero Integer endSec) {}

    public record Task(
            @NotBlank @Size(max = 500) String text,
            @Size(max = 120) String owner,
            @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String due,
            @PositiveOrZero Integer startSec) {}
}
