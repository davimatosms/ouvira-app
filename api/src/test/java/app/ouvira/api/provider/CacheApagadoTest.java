package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import app.ouvira.api.service.GroqQuotaService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Privacidade: apagar a reunião ou a conta tira os textos do cache em memória. */
class CacheApagadoTest {

    @TempDir Path dir;
    GroqSpeechToText stt;
    Path audio;

    @BeforeEach
    void setUp() throws Exception {
        audio = Files.writeString(dir.resolve("p.mp3"), "x");
        AudioConverter converter = mock(AudioConverter.class);
        org.mockito.Mockito.when(converter.splitForTranscription(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(new AudioConverter.Chunk(audio, 0)));
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer.bindTo(builder).build().expect(ExpectedCount.manyTimes(), requestTo("https://groq.test/v1/audio/transcriptions"))
                .andRespond(withSuccess("{\"segments\":[{\"start\":0,\"end\":1,\"text\":\"Oi.\"}]}", MediaType.APPLICATION_JSON));
        stt = new GroqSpeechToText(builder, converter, "chave", "whisper-large-v3", "https://groq.test/v1", ms -> {},
                mock(GroqQuotaService.class));
    }

    private void transcreve(long reuniao) {
        SttScope.of(reuniao, () -> stt.transcribe(audio, "pt"));
    }

    @Test
    void apagarAReuniaoTiraSoOsTextosDelaEApagarAContaTiraTudo() {
        transcreve(1);
        transcreve(2);
        assertEquals(2, stt.cachedChunks(), "mesmo áudio, reuniões diferentes: entradas separadas");

        stt.forget(new TranscriptsForgotten(1L));
        assertEquals(1, stt.cachedChunks());
        transcreve(1); // ainda em andamento quando foi apagada: não volta para a memória
        assertEquals(1, stt.cachedChunks());

        stt.forget(new TranscriptsForgotten(null));
        assertEquals(0, stt.cachedChunks());
    }
}
