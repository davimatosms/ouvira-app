package app.ouvira.api.dto;

import java.time.OffsetDateTime;

/** {@code role} é o papel de quem pediu: {@code "dono"} ou {@code "membro"}. */
public record TeamResponse(Long id, String name, String role, int memberCount, OffsetDateTime createdAt) {}
