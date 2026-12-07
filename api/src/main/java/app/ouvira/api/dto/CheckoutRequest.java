package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;

/** Pedido de assinatura. {@code teamId} e {@code seats} só valem para Equipe e Empresa. */
public record CheckoutRequest(@NotBlank(message = "Escolha um plano.") String plan,
                              @NotBlank(message = "Escolha mensal ou anual.") String interval,
                              Integer seats, Long teamId) {}
