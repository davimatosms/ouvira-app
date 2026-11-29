package app.ouvira.api.provider;

import java.nio.file.Path;

public interface SpeechToText {
    Transcript transcribe(Path audio, String language);
}
