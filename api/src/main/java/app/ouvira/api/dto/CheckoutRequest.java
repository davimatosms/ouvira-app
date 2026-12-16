package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Pedido de assinatura. {@code teamId} e {@code seats} só valem para Equipe e Empresa. */
public record CheckoutRequest(
        @NotBlank(message = "Escolha um plano.")
        @Size(max = 20, message = "O plano pode ter até 20 caracteres.") String plan,
        @NotBlank(message = "Escolha mensal ou anual.")
        @Size(max = 20, message = "O ciclo de cobrança pode ter até 20 caracteres.") String interval,
        Integer seats, Long teamId) {}
