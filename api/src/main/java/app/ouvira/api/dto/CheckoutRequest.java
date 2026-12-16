package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Pedido de assinatura. {@code teamId} e {@code seats} só valem para Equipe e Empresa. {@code teamId} é o id
 * público da equipe (#161; um número ainda vale na transição) e o controller traduz para a chave interna.
 */
public record CheckoutRequest(
        @NotBlank(message = "Escolha um plano.")
        @Size(max = 20, message = "O plano pode ter até 20 caracteres.") String plan,
        @NotBlank(message = "Escolha mensal ou anual.")
        @Size(max = 20, message = "O ciclo de cobrança pode ter até 20 caracteres.") String interval,
        Integer seats,
        @Size(max = 64, message = "O id da equipe pode ter até 64 caracteres.") String teamId) {}
