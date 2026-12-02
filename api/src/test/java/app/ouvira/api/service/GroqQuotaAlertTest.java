package app.ouvira.api.service;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.GroqUsage;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class GroqQuotaAlertTest {

    AdminAlertService alerts = mock(AdminAlertService.class);
    GroqQuotaAlert check = new GroqQuotaAlert(alerts, Clock.fixed(Instant.parse("2026-12-02T23:30:00Z"), ZoneOffset.UTC),
            0.8, 28800, 2000, 200000, 1000);

    @Test
    void abaixoDoLimiteNaoAlerta() {
        check.check("STT", new GroqUsage(23000, 100, 0, null, null));
        check.check("LLM", new GroqUsage(0, 100, 150000, null, null));
        verifyNoInteractions(alerts);
    }

    @Test
    void audioDoDiaAcimaDe80PorCentoAlertaComChaveDoDia() {
        check.check("STT", new GroqUsage(23040, 100, 0, null, null));
        verify(alerts).alert(eq("groq-quota:stt-audio:2026-12-02"), contains("80%"), contains("23040 de 28800"));
        verify(alerts, times(1)).alert(any(), any(), any());
    }

    @Test
    void tokensERequisicoesDoLlm() {
        check.check("LLM", new GroqUsage(0, 900, 190000, null, null));
        verify(alerts).alert(eq("groq-quota:llm-tokens:2026-12-02"), contains("95%"), any());
        verify(alerts).alert(eq("groq-quota:llm-requests:2026-12-02"), contains("90%"), any());
    }
}
