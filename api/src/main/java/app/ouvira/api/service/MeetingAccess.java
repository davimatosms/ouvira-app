package app.ouvira.api.service;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.repository.MeetingRepository;
import org.springframework.stereotype.Service;

/**
 * Regras de acesso a uma reunião. Quem grava é dona; membros de equipes com quem ela compartilhou só leem
 * transcrição, resumo e tarefas.
 *
 * <p><b>PONTO DE CHECAGEM DO ÁUDIO (privacidade):</b> qualquer rota que entregue o áudio (stream, download,
 * URL assinada) DEVE chamar {@link #requireAudioAccess(long, long)} antes de abrir o arquivo. O áudio nunca é
 * compartilhado com equipes, nem por link público. Não troque por {@link #readable(long, long)}.
 */
@Service
public class MeetingAccess {

    private final MeetingRepository meetings;

    public MeetingAccess(MeetingRepository meetings) {
        this.meetings = meetings;
    }

    /** Dona da reunião ou membro de uma equipe com a qual ela foi compartilhada; senão 404. */
    public Meeting readable(long userId, long meetingId) {
        return meetings.findByIdAndOwnerId(meetingId, userId)
                .or(() -> meetings.findSharedWithMember(meetingId, userId))
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
    }

    /** Só a dona; senão 404 (não revela que a reunião existe). Usar em qualquer escrita. */
    public Meeting owned(long userId, long meetingId) {
        return meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
    }

    /** Ponto único de checagem do áudio: SÓ a dona pode ouvir. Equipe, convidado e link público não. */
    public Meeting requireAudioAccess(long userId, long meetingId) {
        return owned(userId, meetingId);
    }
}
