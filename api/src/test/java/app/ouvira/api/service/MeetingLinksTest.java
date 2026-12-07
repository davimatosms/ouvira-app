package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.model.MeetingPlatform;
import org.junit.jupiter.api.Test;

class MeetingLinksTest {

    @Test
    void achaOLinkDoMeetNoMeioDeUmTexto() {
        var link = MeetingLinks.find("Entre em https://meet.google.com/abc-defg-hij?authuser=0 às 10h").orElseThrow();
        assertEquals(MeetingPlatform.MEET, link.platform());
        assertEquals("https://meet.google.com/abc-defg-hij", link.url());
        assertEquals("MEET:abc-defg-hij", link.key());
    }

    @Test
    void achaOLinkDoTeamsEUsaASalaComoChave() {
        String url = "https://teams.microsoft.com/l/meetup-join/19%3ameeting_AbC%40thread.v2/0?context=%7b%22Tid%22%3a%22x%22%7d";
        var link = MeetingLinks.find("<a href=\"" + url + "\">Participar</a>").orElseThrow();
        assertEquals(MeetingPlatform.TEAMS, link.platform());
        assertTrue(link.url().startsWith("https://teams.microsoft.com/l/meetup-join/"));
        // o mesmo convite com outro "context" é a mesma sala
        var outro = MeetingLinks.find("https://teams.microsoft.com/l/meetup-join/19%3ameeting_AbC%40thread.v2/0?context=outro").orElseThrow();
        assertEquals(link.key(), outro.key());
    }

    @Test
    void reconheceZoomMasMarcaComoNaoSuportado() {
        var link = MeetingLinks.find("https://us02web.zoom.us/j/81234567890?pwd=abc").orElseThrow();
        assertEquals(MeetingPlatform.ZOOM, link.platform());
        assertEquals("ZOOM:81234567890", link.key());
        assertFalse(link.platform().supported());
    }

    @Test
    void valeOPrimeiroLinkDoTextoESemLinkNaoAchaNada() {
        var link = MeetingLinks.find("Zoom: https://zoom.us/j/123456789 ou Meet: https://meet.google.com/abc-defg-hij").orElseThrow();
        assertEquals(MeetingPlatform.ZOOM, link.platform());
        assertTrue(MeetingLinks.find(null, "", "sala 3 do prédio").isEmpty());
    }

    @Test
    void linkColadoPrecisaSerSoOLink() {
        assertTrue(MeetingLinks.parse("https://meet.google.com/abc-defg-hij").isPresent());
        assertTrue(MeetingLinks.parse("meet.google.com/abc-defg-hij").isEmpty());
        assertTrue(MeetingLinks.parse("oi https://meet.google.com/abc-defg-hij").isEmpty());
        assertTrue(MeetingLinks.parse(null).isEmpty());
    }
}
