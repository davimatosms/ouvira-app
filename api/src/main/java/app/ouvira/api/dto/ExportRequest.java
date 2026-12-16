package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * {@code tipo}: notion, trello ou slack. {@code conteudo}: "tarefas" ou "resumo".
 * {@code reenviar}: true confirma um envio igual a um que já foi feito (mesmo serviço, conteúdo e destino);
 * sem ele, a API responde 409 em vez de criar duplicatas.
 */
public record ExportRequest(
        @NotBlank(message = "Escolha o serviço.")
        @Size(max = 20, message = "O serviço pode ter até 20 caracteres.") String tipo,
        @NotBlank(message = "Escolha o destino.")
        @Size(max = 200, message = "O destino pode ter até 200 caracteres.") String targetId,
        @NotBlank(message = "Escolha o que enviar: tarefas ou resumo.")
        @Size(max = 20, message = "O conteúdo pode ter até 20 caracteres.") String conteudo,
        Boolean reenviar) {

    public ExportRequest(String tipo, String targetId, String conteudo) {
        this(tipo, targetId, conteudo, null);
    }

    public boolean confirmaReenvio() {
        return Boolean.TRUE.equals(reenviar);
    }
}
