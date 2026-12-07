package app.ouvira.api.model;

import java.util.Locale;

/** Ciclo de cobrança. O valor guardado no banco e na API é o texto em português. */
public enum BillingInterval {
    MENSAL("mensal"),
    ANUAL("anual");

    private final String value;

    BillingInterval(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    /** Aceita "mensal" e "anual" (qualquer caixa); outra coisa dá {@code null}. */
    public static BillingInterval parse(String text) {
        if (text == null) return null;
        String t = text.trim().toLowerCase(Locale.ROOT);
        for (BillingInterval i : values()) if (i.value.equals(t)) return i;
        return null;
    }
}
