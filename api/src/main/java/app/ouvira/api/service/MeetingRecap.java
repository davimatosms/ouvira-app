package app.ouvira.api.service;

import java.util.List;

/** Conteúdo do e-mail de recapitulação após a reunião. {@code link} abre a reunião no app. */
public record MeetingRecap(String title, String link, String summaryMd, List<String> decisions,
                           List<Task> tasks, List<String> openQuestions) {

    public record Task(String text, String owner, String due) {}
}
