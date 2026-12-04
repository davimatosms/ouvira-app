package app.ouvira.api.service;

import java.util.List;

/**
 * Conteúdo do resumo da semana. {@code unsubscribeUrl} desliga só este e-mail, sem login;
 * {@code appUrl} abre o app.
 */
public record WeeklyDigest(String weekLabel, List<Meeting> meetings, List<Decision> decisions, List<Task> openTasks,
                           String appUrl, String unsubscribeUrl) {

    public record Meeting(String title, String dateLabel, String link) {}

    public record Decision(String meetingTitle, String text) {}

    public record Task(String text, String owner, String due, String meetingTitle) {}
}
