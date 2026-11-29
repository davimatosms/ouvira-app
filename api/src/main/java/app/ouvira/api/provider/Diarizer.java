package app.ouvira.api.provider;

import java.nio.file.Path;
import java.util.List;

public interface Diarizer {
    List<SpeakerSegment> diarize(Path audio);
}
