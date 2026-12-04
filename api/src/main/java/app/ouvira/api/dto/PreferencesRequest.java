package app.ouvira.api.dto;

/** Campos opcionais: o que não vier fica como está. */
public record PreferencesRequest(Boolean notifyEmail, Boolean recapEmail, Boolean weeklyEmail) {}
