package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.bot.platform.SpeakerTurn;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpeakerTimelineTest {

    private static final Instant START = Instant.parse("2026-12-17T19:00:00Z");
    private static final long T0 = START.toEpochMilli();

    private static SpeakerTurn at(String name, long startMs, long endMs) {
        return new SpeakerTurn(name, T0 + startMs, T0 + endMs);
    }

    @Test
    void contaDoInicioDaGravacaoEJuntaPausasCurtas() {
        var timeline = new SpeakerTimeline(START, "Ouvira Notetaker");
        timeline.add(List.of(at("Ana", 1_000, 3_000), at("Ana", 3_800, 6_000), at("Bruno", 6_200, 9_000), at("Ana", 12_000, 13_000)));

        assertEquals(List.of(
                new SpeakerTimeline.Turn("Ana", 1_000, 6_000),
                new SpeakerTimeline.Turn("Bruno", 6_200, 9_000),
                new SpeakerTimeline.Turn("Ana", 12_000, 13_000)), timeline.turns());
        assertEquals(2, timeline.people());
    }

    @Test
    void tiraORoboEOMarcadorDeVoce() {
        var timeline = new SpeakerTimeline(START, "Ouvira Notetaker");
        timeline.add(List.of(at("ouvira notetaker", 0, 2_000), at("You", 0, 1_000), at("  Carla   Dias (Você) ", 2_000, 4_000)));

        assertEquals(List.of(new SpeakerTimeline.Turn("Carla Dias", 2_000, 4_000)), timeline.turns());
    }

    @Test
    void falaQueComecouAntesDaGravacaoComecaNoZeroETrechoVazioSai() {
        var timeline = new SpeakerTimeline(START, "Ouvira");
        timeline.add(List.of(at("Ana", -2_000, 1_500), at("Bruno", 5_000, 5_000), at("", 1_000, 2_000), at(null, 1_000, 2_000)));

        assertEquals(List.of(new SpeakerTimeline.Turn("Ana", 0, 1_500)), timeline.turns());
    }

    @Test
    void ordenaTrechosQueChegamForaDeOrdem() {
        var timeline = new SpeakerTimeline(START, "Ouvira");
        timeline.add(List.of(at("Bruno", 5_000, 6_000)));
        timeline.add(List.of(at("Ana", 1_000, 2_000)));

        assertEquals("Ana", timeline.turns().get(0).name());
    }
}
