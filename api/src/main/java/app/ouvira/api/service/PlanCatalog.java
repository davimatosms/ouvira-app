package app.ouvira.api.service;

import app.ouvira.api.model.Plan;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Valores dos planos que se ajustam por configuração: minutos por mês e dias de retenção do áudio. */
@Component
public class PlanCatalog {

    private final int freeMinutes;
    private final int proMinutes;
    private final int equipeMinutes;
    private final int empresaMinutes;
    private final int freeAudioDays;
    private final int paidAudioDays;

    public PlanCatalog(@Value("${ouvira.plans.free-minutes:300}") int freeMinutes,
                       @Value("${ouvira.plans.pro-minutes:1200}") int proMinutes,
                       @Value("${ouvira.plans.equipe-minutes:2400}") int equipeMinutes,
                       @Value("${ouvira.plans.empresa-minutes:6000}") int empresaMinutes,
                       @Value("${ouvira.plans.free-audio-days:7}") int freeAudioDays,
                       @Value("${ouvira.plans.paid-audio-days:365}") int paidAudioDays) {
        this.freeMinutes = freeMinutes;
        this.proMinutes = proMinutes;
        this.equipeMinutes = equipeMinutes;
        this.empresaMinutes = empresaMinutes;
        this.freeAudioDays = freeAudioDays;
        this.paidAudioDays = paidAudioDays;
    }

    /** Padrões do plano de preços (docs/plano-paridade-readai.md, item 11). */
    public static PlanCatalog defaults() {
        return new PlanCatalog(300, 1200, 2400, 6000, 7, 365);
    }

    /** Minutos de reunião por mês, por pessoa (nas equipes, por licença). */
    public int monthlyMinutes(Plan plan) {
        return switch (plan) {
            case FREE -> freeMinutes;
            case PRO -> proMinutes;
            case EQUIPE -> equipeMinutes;
            case EMPRESA -> empresaMinutes;
        };
    }

    /** Quantos dias o áudio fica guardado depois do processamento. */
    public int audioRetentionDays(Plan plan) {
        return plan.isPaid() ? paidAudioDays : freeAudioDays;
    }
}
