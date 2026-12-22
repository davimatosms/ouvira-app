package app.ouvira.api.dto;

import app.ouvira.api.model.AppUser;

/**
 * {@code onboarded}: já passou pelas boas-vindas; o front abre as boas-vindas enquanto for falso.
 * {@code feedbackPrompt}: a pergunta de feedback ainda não abriu sozinha para esta pessoa (POST /api/feedback/prompt).
 * {@code admin}: o e-mail está em {@code ADMIN_EMAILS}; o front mostra o link do painel. Quem decide o acesso
 * continua sendo a API (403 em /api/admin/** para quem não é admin).
 */
public record MeResponse(long id, String name, String email, String avatarUrl, Usage usage, boolean notifyEmail,
                         boolean onboarded, boolean admin, boolean feedbackPrompt) {

    /**
     * {@code minutesToday} e {@code dailyLimit}: o teto do dia (#455). {@code minutesToday} vem da mesma conta que o envio
     * usa para recusar ({@code UsageService.secondsEnqueuedToday}), arredondada para cima, para a tela nunca prometer
     * minutos que o envio recusaria.
     */
    public record Usage(int minutesUsed, int minutesLimit, int minutesToday, int dailyLimit) {

        public Usage(int minutesUsed, int minutesLimit) {
            this(minutesUsed, minutesLimit, 0, 0);
        }
    }

    public MeResponse(long id, String name, String email, String avatarUrl, Usage usage) {
        this(id, name, email, avatarUrl, usage, true, true, false, false);
    }

    public MeResponse(long id, String name, String email, String avatarUrl, Usage usage, boolean notifyEmail) {
        this(id, name, email, avatarUrl, usage, notifyEmail, true, false, false);
    }

    public static MeResponse of(AppUser u, int minutesLimit, boolean admin) {
        return of(u, minutesLimit, 0, 0, admin);
    }

    public static MeResponse of(AppUser u, int minutesLimit, long secondsToday, int dailyLimit, boolean admin) {
        int minutesToday = (int) ((Math.max(0, secondsToday) + 59) / 60);
        return new MeResponse(u.getId(), u.getName(), u.getEmail(), u.getAvatarUrl(),
                new Usage(u.getMonthlySecondsUsed() / 60, minutesLimit, minutesToday, dailyLimit), u.isNotifyEmail(),
                u.getOnboardedAt() != null, admin, u.getFeedbackPromptedAt() == null);
    }
}
