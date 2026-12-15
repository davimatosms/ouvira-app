package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Resposta do modelo para as notas ao vivo: Markdown curto (tópicos, decisões, tarefas). */
public record LiveNotesLlm(@NotBlank @Size(max = 6000) String notesMd) {}
