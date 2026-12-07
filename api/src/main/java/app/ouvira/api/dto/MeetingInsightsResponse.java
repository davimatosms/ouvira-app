package app.ouvira.api.dto;

import java.util.List;

/**
 * Sentimento e engajamento de uma reunião, estimados só pela fala. {@code detailed} é verdadeiro para a dona
 * (vê todos os falantes); para um membro de equipe vêm só os agregados da reunião e, se houver um falante com o
 * nome dele, a própria linha em {@code speakers}.
 */
public record MeetingInsightsResponse(Long meetingId, boolean detailed, MeetingSentiment.Mood tone,
                                      List<MeetingSentiment.TopicMood> topics, MeetingEngagement engagement,
                                      List<SpeakerInsight> speakers, String note) {

    public record MeetingEngagement(int score, String level, List<String> reasons) {}

    public record SpeakerEngagement(int score, int questions, int turns, int acknowledgments,
                                    Double avgResponseSec, double talkPercent, List<String> reasons) {}

    public record SpeakerInsight(String label, String name, String color, MeetingSentiment.Mood sentiment,
                                 SpeakerEngagement engagement) {}
}
