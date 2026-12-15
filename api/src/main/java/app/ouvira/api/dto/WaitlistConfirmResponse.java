package app.ouvira.api.dto;

/**
 * Resposta da confirmação da lista de espera, para a página de confirmação.
 *
 * @param refCode   código de indicação da pessoa (link: {@code /?ref=CODIGO})
 * @param referrals indicações que já confirmaram o e-mail
 * @param position  posição na fila do beta (1 = próxima a ser convidada); null se já foi convidada ou já tem conta
 */
public record WaitlistConfirmResponse(String status, String refCode, long referrals, Long position) {}
