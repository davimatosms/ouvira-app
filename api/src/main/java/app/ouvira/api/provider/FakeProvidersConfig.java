package app.ouvira.api.provider;

import app.ouvira.api.dto.AskLlmAnswer;
import app.ouvira.api.dto.MeetingSummary;
import java.nio.file.Path;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fornecedores falsos (etapa 4): devolvem uma reunião de exemplo em PT-BR.
 * Só entram se não houver implementação real (Groq, ffmpeg e sherpa; ver o README).
 */
@Configuration
public class FakeProvidersConfig {

    @Bean
    @ConditionalOnMissingBean(SpeechToText.class)
    SpeechToText fakeSpeechToText() {
        return (Path audio, String language) -> {
            List<Transcript.Segment> segments = List.of(
                    new Transcript.Segment(0, 12_000, "Bom dia, pessoal. Vamos começar revisando o que ficou da última semana."),
                    new Transcript.Segment(12_000, 30_000, "O lançamento da versão nova está de pé, falta só fechar a documentação."),
                    new Transcript.Segment(30_000, 48_000, "Combinado, eu cuido da documentação até sexta-feira."),
                    new Transcript.Segment(48_000, 70_000, "Ótimo. Então decidimos manter a data de lançamento e priorizar os testes."),
                    new Transcript.Segment(70_000, 90_000, "Perfeito. Alguém precisa avisar o time de suporte sobre as mudanças."));
            String text = String.join(" ", segments.stream().map(Transcript.Segment::text).toList());
            return new Transcript(language, text, segments);
        };
    }

    @Bean
    @ConditionalOnMissingBean(Diarizer.class)
    Diarizer fakeDiarizer() {
        return audio -> List.of(
                new SpeakerSegment(0, 30_000, "SPEAKER_00"),
                new SpeakerSegment(30_000, 48_000, "SPEAKER_01"),
                new SpeakerSegment(48_000, 70_000, "SPEAKER_00"),
                new SpeakerSegment(70_000, 90_000, "SPEAKER_01"));
    }

    /** Sem ffmpeg (desenvolvimento): não converte nada e diz que a reunião tem 90 s. */
    @Bean
    @ConditionalOnMissingBean(AudioConverter.class)
    AudioConverter fakeAudioConverter() {
        return new AudioConverter() {
            @Override
            public int durationSec(Path audio) {
                return 90;
            }

            @Override
            public Path toWav16kMono(Path audio, Path outDir) {
                return audio;
            }

            @Override
            public Path toOpus(Path audio, Path outDir) {
                return audio;
            }

            @Override
            public List<Chunk> splitForTranscription(Path audio, Path outDir) {
                return List.of(new Chunk(audio, 0));
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(LlmClient.class)
    LlmClient fakeLlmClient() {
        return new LlmClient() {
            @Override
            public <T> T structured(String prompt, Class<T> schema) {
                if (schema == app.ouvira.api.dto.LiveNotesLlm.class) {
                    return schema.cast(new app.ouvira.api.dto.LiveNotesLlm(
                            "- Lançamento da versão nova mantido\n- Documentação até sexta-feira"));
                }
                if (schema == AskLlmAnswer.class) {
                    return schema.cast(new AskLlmAnswer(
                            "Resposta de exemplo (modo de desenvolvimento, sem Groq), com base no primeiro trecho.", List.of(1)));
                }
                MeetingSummary result = new MeetingSummary(
                        "Reunião de alinhamento sobre o lançamento da versão nova. O time confirmou a data e "
                                + "concordou em priorizar os testes.",
                        List.of("Manter a data de lançamento.", "Priorizar os testes antes do lançamento."),
                        List.of(new MeetingSummary.Task("Fechar a documentação até sexta-feira", "Falante 2", null, 30),
                                new MeetingSummary.Task("Avisar o time de suporte sobre as mudanças", null, null, 70)),
                        List.of(new MeetingSummary.Topic("Status do lançamento", 0, 30),
                                new MeetingSummary.Topic("Documentação e testes", 30, 70),
                                new MeetingSummary.Topic("Aviso ao suporte", 70, 90)),
                        List.of("Quem vai avisar o time de suporte sobre as mudanças?"));
                return schema.cast(result);
            }
        };
    }

    /** Sem o modelo ONNX (desenvolvimento e testes): vetores determinísticos por palavras em comum. */
    @Bean
    @ConditionalOnMissingBean(Embedder.class)
    Embedder fakeEmbedder() {
        return new FakeEmbedder();
    }
}
