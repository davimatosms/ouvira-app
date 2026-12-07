package app.ouvira.api.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Coaching Trends: uma linha por semana (segunda-feira) das últimas N semanas, sem buracos. Semana sem reunião
 * vem com {@code meetings = 0} e métricas nulas. As métricas são do falante identificado como o usuário e, na
 * reunião em que ele não foi achado, a média de todos (ver {@code identified}). Só o próprio usuário vê.
 */
public record CoachWeeklyTrendsResponse(int weeks, String note, List<Week> series) {

    public record Week(LocalDate weekStart, int meetings, int identified, Double wordsPerMinute,
                       Double fillersPerMinute, Double longestMonologueSec, Double interruptionsMade,
                       Double engagement, Double sentiment) {}
}
