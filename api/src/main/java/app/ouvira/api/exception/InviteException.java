package app.ouvira.api.exception;

/** Cadastro barrado pelo beta fechado. Vira {@code 403 { status, message, code }}. */
public class InviteException extends RuntimeException {

    /** Códigos estáveis do contrato (docs/api-contrato.md, "Beta fechado"). */
    public enum Code {
        INVITE_INVALID("Este convite não é válido. Confira o link do e-mail."),
        INVITE_EXPIRED("Este convite expirou. Peça um novo para a equipe."),
        INVITE_ALREADY_USED("Este convite já foi usado."),
        INVITE_EMAIL_MISMATCH("Este convite foi enviado para outro e-mail. Entre com o e-mail que recebeu o convite."),
        /** Resposta única para quem não tem convite pendente: não revela se o e-mail está na lista (LGPD). */
        INVITE_REQUIRED("O Ouvira está em beta fechado. Se você estiver na lista, vai receber o convite por e-mail.");

        private final String message;

        Code(String message) { this.message = message; }

        public String message() { return message; }
    }

    private final Code code;

    public InviteException(Code code) {
        super(code.message());
        this.code = code;
    }

    public Code getCode() { return code; }
}
