package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.ouvira.api.model.Meeting;
import app.ouvira.api.provider.SpeakerSegment;
import app.ouvira.api.repository.BotSessionRepository;
import app.ouvira.api.repository.MeetingRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MeetSpeakersTest {

    @Test
    void limpaOQueAExtensaoMandou() {
        String raw = """
                {"turns":[
                  {"name":"  Bia  Lima ","startMs":5000,"endMs":9000},
                  {"name":"Caio","startMs":0,"endMs":3000},
                  {"name":"","startMs":1,"endMs":2},
                  {"name":"Fim antes","startMs":10,"endMs":5},
                  {"name":"Negativo","startMs":-1,"endMs":5},
                  {"startMs":1,"endMs":2},
                  "lixo"
                ]}""";
        assertThat(MeetSpeakers.fromClient(raw)).isEqualTo(
                "[{\"name\":\"Caio\",\"startMs\":0,\"endMs\":3000},{\"name\":\"Bia Lima\",\"startMs\":5000,\"endMs\":9000}]");
    }

    @Test
    void semNadaAproveitavelGuardaNulo() {
        assertThat(MeetSpeakers.fromClient(null)).isNull();
        assertThat(MeetSpeakers.fromClient("  ")).isNull();
        assertThat(MeetSpeakers.fromClient("{\"turns\":[]}")).isNull();
        assertThat(MeetSpeakers.fromClient("{\"outra\":1}")).isNull();
        assertThat(MeetSpeakers.fromClient("não é json")).isNull();
    }

    @Test
    void nomeLongoDemaisFicaDeFora() {
        String longo = "a".repeat(201);
        assertThat(MeetSpeakers.fromClient("{\"turns\":[{\"name\":\"" + longo + "\",\"startMs\":0,\"endMs\":1}]}")).isNull();
    }

    @Test
    void semRoboUsaOQueAExtensaoMandou() {
        BotSessionRepository sessions = mock(BotSessionRepository.class);
        MeetingRepository meetings = mock(MeetingRepository.class);
        when(sessions.findByMeetingId(7L)).thenReturn(List.of());
        Meeting m = mock(Meeting.class);
        when(m.getSpeakersJson()).thenReturn("[{\"name\":\"Caio\",\"startMs\":0,\"endMs\":3000}]");
        when(meetings.findById(7L)).thenReturn(Optional.of(m));

        List<SpeakerSegment> out = new MeetSpeakers(sessions, meetings, new ObjectMapper()).timeline(7L);

        assertThat(out).hasSize(1);
        assertThat(MeetSpeakers.nameOf(out.get(0).speakerId())).isEqualTo("Caio");
    }
}
