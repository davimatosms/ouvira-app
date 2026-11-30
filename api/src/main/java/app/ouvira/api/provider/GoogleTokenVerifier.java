package app.ouvira.api.provider;

/** Valida o ID token do Google Identity Services. Lança {@link IllegalArgumentException} se inválido. */
public interface GoogleTokenVerifier {
    GoogleIdentity verify(String idToken);
}
