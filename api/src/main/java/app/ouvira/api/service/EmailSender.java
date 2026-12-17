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

    /** Transcrição para quem participou de uma reunião agendada (#317), com link de descadastro. */
    void sendParticipantTranscript(String to, String title, java.time.Instant meetingAt, String link, String unsubscribeUrl);

    /** Alerta operacional para o admin (falha de job, cota da Groq). */
    void sendAdminAlert(String to, String subject, String body);

    /** Aviso de convite para uma equipe. Padrão: reaproveita o envio simples; quem quiser HTML sobrescreve. */
    default void sendTeamInvite(String to, String teamName, String invitedBy, String link) {
        sendAdminAlert(to, invitedBy + " convidou você para a equipe " + teamName,
                invitedBy + " convidou você para a equipe \"" + teamName + "\" na Ouvira.\n\nPara aceitar ou recusar, entre em:\n"
                        + link + "\n\nSe você não esperava este convite, é só ignorar.\n\nEquipe Ouvira");
    }
}
