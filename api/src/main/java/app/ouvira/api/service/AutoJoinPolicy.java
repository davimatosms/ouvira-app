package app.ouvira.api.service;

import app.ouvira.api.model.AutoJoinRule;
import app.ouvira.api.model.CalendarEvent;

/**
 * Decide se o robô entra numa reunião da agenda, como no read.ai: a escolha feita no evento vence; sem ela vale a
 * regra do usuário (todas, só as que organiza, só com convidados externos, nenhuma). Zoom não entra (ainda).
 */
public final class AutoJoinPolicy {

    private AutoJoinPolicy() {}

    public static boolean shouldJoin(AutoJoinRule rule, Boolean eventChoice, CalendarEvent event) {
        if (!event.getPlatform().supported()) return false;
        if (eventChoice != null) return eventChoice;
        return byRule(rule, event.isOrganizerSelf(), event.isExternalGuests());
    }

    public static boolean byRule(AutoJoinRule rule, boolean organizerSelf, boolean externalGuests) {
        return switch (rule) {
            case TODAS -> true;
            case ORGANIZO -> organizerSelf;
            case EXTERNOS -> externalGuests;
            case NENHUMA -> false;
        };
    }
}
