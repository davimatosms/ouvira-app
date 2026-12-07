package app.ouvira.api.provider;

import java.io.IOException;
import java.util.Map;

/** Envia o POST de um webhook. Implementação real: {@link SafeWebhookSender}. */
public interface WebhookSender {

    /** Devolve o código HTTP. Não segue redirecionamentos (um 3xx volta como está). */
    int post(String url, Map<String, String> headers, byte[] body) throws IOException;
}
