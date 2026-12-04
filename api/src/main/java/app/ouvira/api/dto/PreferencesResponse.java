package app.ouvira.api.dto;

import app.ouvira.api.model.AppUser;

/**
 * Preferências de e-mail: {@code notifyEmail} é o aviso simples de "reunião pronta" (e só vale quando a
 * recapitulação está desligada), {@code recapEmail} a recapitulação completa após cada reunião e
 * {@code weeklyEmail} o resumo de sexta-feira.
 */
public record PreferencesResponse(boolean notifyEmail, boolean recapEmail, boolean weeklyEmail) {

    public static PreferencesResponse of(AppUser u) {
        return new PreferencesResponse(u.isNotifyEmail(), u.isRecapEmail(), u.isWeeklyEmail());
    }
}
