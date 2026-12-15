package app.ouvira.api.dto;

import java.util.UUID;

import java.time.OffsetDateTime;

/** {@code role} é o papel de quem pediu: {@code "dono"} ou {@code "membro"}. */
public record TeamResponse(UUID id, String name, String role, int memberCount, OffsetDateTime createdAt) {}
