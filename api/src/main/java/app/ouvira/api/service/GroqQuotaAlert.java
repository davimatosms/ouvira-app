package app.ouvira.api.service;

import app.ouvira.api.model.GroqUsage;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Avisa o admin quando o uso diário da Groq (janela UTC) passa de {@code ouvira.alerts.groq-daily-threshold}
 * (padrão 0,8) em algum limite do plano gratuito. Uma chave por limite e por dia: no máximo um e-mail
 * por limite por dia (e nunca dois dentro da janela de deduplicação).
 */
@Component
public class GroqQuotaAlert {

    private final AdminAlertService alerts;
    private final Clock clock;
    private final double threshold;
    private final long sttAudioPerDay;
    private final long sttRequestsPerDay;
    private final long llmTokensPerDay;
    private final long llmRequestsPerDay;

    public GroqQuotaAlert(AdminAlertService alerts, Clock clock,
                          @Value("${ouvira.alerts.groq-daily-threshold:0.8}") double threshold,
                          @Value("${ouvira.groq.limits.stt-audio-seconds-per-day-alert:7200}") long sttAudioPerDay,
                          @Value("${ouvira.groq.limits.stt-requests-per-day:100}") long sttRequestsPerDay,
                          @Value("${ouvira.groq.limits.llm-tokens-per-day:200000}") long llmTokensPerDay,
                          @Value("${ouvira.groq.limits.llm-requests-per-day:1000}") long llmRequestsPerDay) {
        this.alerts = alerts;
        this.clock = clock;
        this.threshold = threshold;
        this.sttAudioPerDay = sttAudioPerDay;
        this.sttRequestsPerDay = sttRequestsPerDay;
        this.llmTokensPerDay = llmTokensPerDay;
        this.llmRequestsPerDay = llmRequestsPerDay;
    }

    /** Chamado depois de registrar uso, com o acumulado do dia daquele tipo (STT ou LLM). */
    public void check(String kind, GroqUsage day) {
        if (GroqQuotaService.STT.equals(kind)) {
            check("stt-audio", "segundos de áudio (Whisper)", day.audioSeconds(), sttAudioPerDay);
            check("stt-requests", "requisições de transcrição", day.requests(), sttRequestsPerDay);
        } else if (GroqQuotaService.STT_TURBO.equals(kind)) {
            check("stt-turbo-audio", "segundos de áudio (Whisper turbo)", day.audioSeconds(), sttAudioPerDay);
            check("stt-turbo-requests", "requisições de transcrição (turbo)", day.requests(), sttRequestsPerDay);
        } else if (GroqQuotaService.LLM.equals(kind)) {
            check("llm-tokens", "tokens do resumo (LLM)", day.tokens(), llmTokensPerDay);
            check("llm-requests", "requisições do resumo (LLM)", day.requests(), llmRequestsPerDay);
        }
    }

    private void check(String resource, String label, long used, long limit) {
        if (limit <= 0 || used < threshold * limit) return;
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        long pct = Math.round(100.0 * used / limit);
        alerts.alert("groq-quota:" + resource + ":" + today,
                "Cota diária da Groq em " + pct + "% (" + label + ")",
                "O uso de hoje (" + today + ", UTC) da cota gratuita da Groq chegou a " + used + " de " + limit
                        + " " + label + " (" + pct + "%).\n\nA fila adia jobs quando a cota acaba e volta na próxima janela."
                        + "\nLimite do alerta: " + Math.round(threshold * 100) + "%.");
    }
}
