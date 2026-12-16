package app.ouvira.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Todos os campos são opcionais: só o que vier preenchido é alterado. */
public record UpdateMeetingRequest(
        @Size(max = 200, message = "O título pode ter até 200 caracteres.") String title,
        @Size(max = 10000, message = "O resumo pode ter até 10000 caracteres.") String summary,
        @Size(max = 100, message = "Dá para renomear até 100 falantes.")
        @Valid List<SpeakerRename> speakers) {

    public record SpeakerRename(
            @Size(max = 40, message = "O identificador do falante pode ter até 40 caracteres.") String label,
            @Size(max = 80, message = "O nome pode ter até 80 caracteres.") String name) {}
}
