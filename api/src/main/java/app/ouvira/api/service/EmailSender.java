package app.ouvira.api.service;

public interface EmailSender {
    void sendWaitlistConfirmation(String to, String confirmUrl);

    void sendLoginCode(String to, String code);

    void sendMeetingReady(String to, String title, String link);

    /** Recapitulação após a reunião (resumo, decisões, tarefas e link), em HTML + texto. */
    void sendMeetingRecap(String to, MeetingRecap recap);

    /** Resumo da semana (sexta-feira), em HTML + texto. */
    void sendWeeklyDigest(String to, WeeklyDigest digest);

    /** Convite do beta fechado: código de uso único, link e até quando vale. */
    void sendInvite(String to, String code, String link, java.time.Instant expiresAt);

    /** Alerta operacional para o admin (falha de job, cota da Groq). */
    void sendAdminAlert(String to, String subject, String body);
}
