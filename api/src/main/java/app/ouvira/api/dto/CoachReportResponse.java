package app.ouvira.api.dto;

import java.util.List;

/** Coach de fala de uma reunião: uma entrada por falante, na ordem dos falantes da reunião. */
public record CoachReportResponse(Long meetingId, Integer durationSec, List<SpeakerCoach> speakers) {

    public record SpeakerCoach(String label, String name, String color, double talkSeconds, double talkPercent,
                               int words, double wordsPerMinute, List<FillerCount> fillers, int fillerTotal,
                               double fillersPerMinute, double longestMonologueSec, int interruptionsMade,
                               int interruptionsReceived) {}

    public record FillerCount(String term, int count) {}
}
