package app.ouvira.api.model;

/**
 * Por que uma reunião falhou. Lista estável, exposta na API ({@code errorCode}); o significado de cada
 * código está em {@code docs/api-contrato.md}. Não renomear: o front escolhe a mensagem por ele.
 */
public enum MeetingErrorCode {
    AUDIO_NOT_FOUND,
    AUDIO_INVALID,
    AUDIO_TOO_LONG,
    TRANSCRIPTION_FAILED,
    DIARIZATION_FAILED,
    SUMMARY_FAILED,
    QUOTA_EXCEEDED,
    /** O áudio não tem fala que dê para transcrever (silêncio, microfones fechados ou o robô sem som da chamada). */
    NO_SPEECH,
    INTERNAL;

    /** Código para uma falha comum (não permanente) na etapa {@code step} do pipeline. */
    public static MeetingErrorCode forStep(String step) {
        if (step == null) return INTERNAL;
        return switch (step) {
            case "TRANSCRIBE" -> TRANSCRIPTION_FAILED;
            case "DIARIZE" -> DIARIZATION_FAILED;
            case "SUMMARIZE" -> SUMMARY_FAILED;
            default -> INTERNAL;
        };
    }
}
