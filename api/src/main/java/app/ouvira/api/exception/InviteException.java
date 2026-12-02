package app.ouvira.api.exception;

/** Cadastro barrado pelo beta fechado. Vira {@code 403 { status, message, code }}. */
public class InviteException extends RuntimeException {

    /** Códigos estáveis do contrato (docs/api-contrato.md, "Beta fechado"). */
    public enum Code {
        INVITE_INVALID("Este convite não é válido. Confira o link do e-mail."),
        INVITE_EXPIRED("Este convite expirou. Peça um novo para a equipe."),
        INVITE_ALREADY_USED("Este convite já foi usado."),
        NOT_INVITED_YET("Ainda não é sua vez. Avisaremos por e-mail quando seu convite sair."),
        INVITE_REQUIRED("A Ouvira está em beta fechado. Entre na lista de espera.");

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
