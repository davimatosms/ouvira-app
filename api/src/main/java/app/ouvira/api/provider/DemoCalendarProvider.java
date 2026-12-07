package app.ouvira.api.provider;

import app.ouvira.api.model.CalendarType;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Agenda de mentira para desenvolvimento e demonstração: não fala com ninguém, "autoriza" na hora e devolve
 * quatro reuniões fixas (horários redondos a partir de agora, estáveis entre sincronizações).
 * Só existe com {@code ouvira.calendar.demo-enabled=true} (perfil local); em produção fica indisponível.
 */
@Component
public class DemoCalendarProvider implements CalendarProvider {

    static final String DEMO_EMAIL = "voce@demo.ouvira.app";

    private final boolean enabled;
    private final Clock clock;

    @Autowired
    public DemoCalendarProvider(@Value("${ouvira.calendar.demo-enabled:false}") boolean enabled, Clock clock) {
        this.enabled = enabled;
        this.clock = clock;
    }

    @Override
    public CalendarType type() { return CalendarType.DEMO; }

    @Override
    public boolean available() { return enabled; }

    @Override
    public String authorizationUrl(String state, String callbackUrl) {
        return callbackUrl + "?code=demo&state=" + ProviderCalls.enc(state);
    }

    @Override
    public Tokens exchange(String code, String callbackUrl) {
        return new Tokens("demo-access", "demo-refresh", Instant.now(clock).plus(Duration.ofDays(365)), "demo", DEMO_EMAIL);
    }

    @Override
    public Tokens refresh(String refreshToken) {
        return new Tokens("demo-access", refreshToken, Instant.now(clock).plus(Duration.ofDays(365)), "demo", DEMO_EMAIL);
    }

    @Override
    public SyncResult sync(String accessToken, String syncToken, Instant from, Instant to, String accountEmail) {
        Instant now = Instant.now(clock);
        Instant base = now.truncatedTo(ChronoUnit.HOURS).plus(Duration.ofMinutes(((now.atOffset(ZoneOffset.UTC).getMinute() / 15) + 1) * 15L));
        base = base.plus(Duration.ofMinutes(15));
        String day = LocalDate.ofInstant(now, ZoneOffset.UTC).toString();
        Attendee me = new Attendee(DEMO_EMAIL, "Você", true);
        Attendee ana = new Attendee("ana@demo.ouvira.app", "Ana", false);
        Attendee cliente = new Attendee("carlos@cliente.com.br", "Carlos (cliente)", false);
        List<EventData> events = List.of(
                new EventData("demo-" + day + "-1", "Daily do time", base, base.plus(Duration.ofMinutes(15)),
                        "https://meet.google.com/abc-defg-hij", DEMO_EMAIL, true, List.of(me, ana), false),
                new EventData("demo-" + day + "-2", "Reunião com o cliente", base.plus(Duration.ofHours(2)), base.plus(Duration.ofHours(3)),
                        "https://teams.microsoft.com/l/meetup-join/19%3ameeting_demo%40thread.v2/0", "ana@demo.ouvira.app", false,
                        List.of(me, ana, cliente), false),
                new EventData("demo-" + day + "-3", "Planejamento do trimestre", base.plus(Duration.ofHours(26)), base.plus(Duration.ofHours(27)),
                        "https://meet.google.com/xyz-wvut-rst", "ana@demo.ouvira.app", false, List.of(me, ana), false),
                new EventData("demo-" + day + "-4", "Workshop de produto (Zoom)", base.plus(Duration.ofHours(30)), base.plus(Duration.ofHours(31)),
                        "https://us02web.zoom.us/j/81234567890", DEMO_EMAIL, true, List.of(me, cliente), false));
        return new SyncResult(events, "demo-sync", true, DEMO_EMAIL);
    }
}
