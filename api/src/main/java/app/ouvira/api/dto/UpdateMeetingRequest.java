package app.ouvira.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Todos os campos são opcionais: só o que vier preenchido é alterado. */
public record UpdateMeetingRequest(
        @Size(max = 200, message = "O título pode ter até 200 caracteres.") String title,
        String summary,
        @Valid List<SpeakerRename> speakers) {

    public record SpeakerRename(String label, @Size(max = 80, message = "O nome pode ter até 80 caracteres.") String name) {}
}
