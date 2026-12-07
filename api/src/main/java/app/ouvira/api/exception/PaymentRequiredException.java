package app.ouvira.api.exception;

/** Recurso de plano pago pedido por quem está no Grátis: 402, com código estável para o front. */
public class PaymentRequiredException extends RuntimeException {

    public static final String PLAN_REQUIRED = "PLAN_REQUIRED";

    public PaymentRequiredException(String message) {
        super(message);
    }
}
