package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.model.IntegrationType;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class OAuthStateServiceTest {

    static final Instant T0 = Instant.parse("2026-12-04T12:00:00Z");

    @Test
    void estadoValidoVoltaComUsuarioEServico() {
        OAuthStateService s = new OAuthStateService("segredo", Clock.fixed(T0, ZoneOffset.UTC));
        var st = s.verify(s.issue(42, IntegrationType.SLACK)).orElseThrow();
        assertEquals(42, st.userId());
        assertEquals(IntegrationType.SLACK, st.type());
    }

    @Test
    void estadoVencidoOuAdulteradoOuDeOutroSegredoEhRejeitado() {
        OAuthStateService s = new OAuthStateService("segredo", Clock.fixed(T0, ZoneOffset.UTC));
        String state = s.issue(42, IntegrationType.NOTION);
        assertTrue(new OAuthStateService("segredo", Clock.fixed(T0.plusSeconds(601), ZoneOffset.UTC)).verify(state).isEmpty());
        assertTrue(new OAuthStateService("outro", Clock.fixed(T0, ZoneOffset.UTC)).verify(state).isEmpty());
        assertTrue(s.verify(state.substring(0, state.length() - 2) + "xx").isEmpty());
        assertTrue(s.verify("lixo").isEmpty());
        assertTrue(s.verify(null).isEmpty());
    }
}
