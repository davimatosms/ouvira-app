package app.ouvira.api.dto;

/** Se a assinatura está aberta. {@code message} só vem quando está fechada (beta sem Stripe). */
public record BillingStatusResponse(boolean checkoutOpen, String message) {}
