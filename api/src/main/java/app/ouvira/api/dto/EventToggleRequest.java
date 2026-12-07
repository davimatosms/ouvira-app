package app.ouvira.api.dto;

/** {@code autoJoin}: true = o Ouvira entra, false = não entra, null = volta a valer a regra geral. */
public record EventToggleRequest(Boolean autoJoin) {}
