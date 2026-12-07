package app.ouvira.api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Relógios da agenda e do robô: a cada 30 s cria as sessões do que começa em breve (cerca de 1 min antes o robô
 * entra) e limpa o que travou; a cada minuto o polling de reserva das agendas (os avisos do Google e da Microsoft
 * são o caminho principal, mas expiram ou falham).
 */
@Component
public class AgendaScheduler {

    private static final Logger log = LoggerFactory.getLogger(AgendaScheduler.class);

    private final BotService bots;
    private final CalendarService calendars;
    private final boolean enabled;

    public AgendaScheduler(BotService bots, CalendarService calendars, @Value("${ouvira.bot.enabled:true}") boolean enabled) {
        this.bots = bots;
        this.calendars = calendars;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${ouvira.bot.schedule-ms:30000}", initialDelayString = "${ouvira.bot.schedule-ms:30000}")
    public void scheduleBots() {
        if (!enabled) return;
        try {
            bots.scheduleUpcoming();
            bots.sweep();
        } catch (RuntimeException e) {
            log.error("Falha ao agendar os robôs", e);
        }
    }

    @Scheduled(fixedDelayString = "${ouvira.calendar.poll-tick-ms:60000}", initialDelayString = "${ouvira.calendar.poll-tick-ms:60000}")
    public void pollCalendars() {
        if (!enabled) return;
        try {
            calendars.pollAll();
        } catch (RuntimeException e) {
            log.error("Falha no polling das agendas", e);
        }
    }
}
