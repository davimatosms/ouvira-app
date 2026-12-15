package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Pedido de assinatura. {@code teamId} e {@code seats} só valem para Equipe e Empresa. {@code teamId} é o id
 * público da equipe (#161; um número ainda vale na transição) e o controller traduz para a chave interna.
 */
public record CheckoutRequest(@NotBlank(message = "Escolha um plano.") String plan,
                              @NotBlank(message = "Escolha mensal ou anual.") String interval,
                              Integer seats, String teamId) {}
