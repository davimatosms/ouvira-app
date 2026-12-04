package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.repository.MeetingRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MeetingAccessTest {

    MeetingRepository meetings = mock(MeetingRepository.class);
    MeetingAccess access = new MeetingAccess(meetings);
    Meeting meeting = new Meeting(1L, "Daily", "geral", "upload");

    @Test
    void membroDaEquipeLeMasNaoOuveOAudio() {
        when(meetings.findByIdAndOwnerId(9L, 2L)).thenReturn(Optional.empty());
        when(meetings.findSharedWithMember(9L, 2L)).thenReturn(Optional.of(meeting));

        assertSame(meeting, access.readable(2L, 9L));
        assertThrows(NotFoundException.class, () -> access.requireAudioAccess(2L, 9L));
        assertThrows(NotFoundException.class, () -> access.owned(2L, 9L));
    }

    @Test
    void donaLeEOuveOAudio() {
        when(meetings.findByIdAndOwnerId(9L, 1L)).thenReturn(Optional.of(meeting));
        assertSame(meeting, access.readable(1L, 9L));
        assertSame(meeting, access.requireAudioAccess(1L, 9L));
    }

    @Test
    void deForaRecebe404() {
        when(meetings.findByIdAndOwnerId(9L, 3L)).thenReturn(Optional.empty());
        when(meetings.findSharedWithMember(9L, 3L)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> access.readable(3L, 9L));
    }
}
