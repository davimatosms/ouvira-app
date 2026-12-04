package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;

/** {@code tipo}: notion, trello ou slack. {@code conteudo}: "tarefas" ou "resumo". */
public record ExportRequest(@NotBlank(message = "Escolha o serviço.") String tipo,
                            @NotBlank(message = "Escolha o destino.") String targetId,
                            @NotBlank(message = "Escolha o que enviar: tarefas ou resumo.") String conteudo) {}
