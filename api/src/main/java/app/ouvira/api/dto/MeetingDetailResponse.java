package app.ouvira.api.dto;

import app.ouvira.api.model.MeetingErrorCode;
import java.time.OffsetDateTime;
import java.util.List;

public record MeetingDetailResponse(Long id, String title, String type, String status, Integer durationSec,
                                    OffsetDateTime createdAt, List<SpeakerResponse> speakers,
                                    List<SegmentResponse> segments, String summary, List<String> decisions,
                                    List<TaskResponse> tasks, Long queuePosition, String etaText,
                                    MeetingErrorCode errorCode, boolean audioAvailable,
                                    OffsetDateTime audioExpiresAt, List<TopicResponse> topics,
                                    List<String> openQuestions, List<SpeakerStatResponse> speakerStats,
                                    boolean mine) {

    public MeetingDetailResponse(Long id, String title, String type, String status, Integer durationSec,
                                 OffsetDateTime createdAt, List<SpeakerResponse> speakers,
                                 List<SegmentResponse> segments, String summary, List<String> decisions,
                                 List<TaskResponse> tasks) {
        this(id, title, type, status, durationSec, createdAt, speakers, segments, summary, decisions, tasks, null, null,
                null, false, null, List.of(), List.of(), List.of(), true);
    }

    public MeetingDetailResponse(Long id, String title, String type, String status, Integer durationSec,
                                 OffsetDateTime createdAt, List<SpeakerResponse> speakers,
                                 List<SegmentResponse> segments, String summary, List<String> decisions,
                                 List<TaskResponse> tasks, Long queuePosition, String etaText,
                                 MeetingErrorCode errorCode) {
        this(id, title, type, status, durationSec, createdAt, speakers, segments, summary, decisions, tasks,
                queuePosition, etaText, errorCode, false, null, List.of(), List.of(), List.of(), true);
    }

    public MeetingDetailResponse(Long id, String title, String type, String status, Integer durationSec,
                                 OffsetDateTime createdAt, List<SpeakerResponse> speakers,
                                 List<SegmentResponse> segments, String summary, List<String> decisions,
                                 List<TaskResponse> tasks, Long queuePosition, String etaText,
                                 MeetingErrorCode errorCode, boolean audioAvailable, OffsetDateTime audioExpiresAt) {
        this(id, title, type, status, durationSec, createdAt, speakers, segments, summary, decisions, tasks,
                queuePosition, etaText, errorCode, audioAvailable, audioExpiresAt, List.of(), List.of(), List.of(), true);
    }

    public MeetingDetailResponse(Long id, String title, String type, String status, Integer durationSec,
                                 OffsetDateTime createdAt, List<SpeakerResponse> speakers,
                                 List<SegmentResponse> segments, String summary, List<String> decisions,
                                 List<TaskResponse> tasks, Long queuePosition, String etaText,
                                 MeetingErrorCode errorCode, List<TopicResponse> topics,
                                 List<String> openQuestions, List<SpeakerStatResponse> speakerStats) {
        this(id, title, type, status, durationSec, createdAt, speakers, segments, summary, decisions, tasks,
                queuePosition, etaText, errorCode, false, null, topics, openQuestions, speakerStats, true);
    }
}
