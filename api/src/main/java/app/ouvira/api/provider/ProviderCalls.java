package app.ouvira.api.provider;

import app.ouvira.api.exception.IntegrationProviderException;
import app.ouvira.api.exception.IntegrationProviderException.Kind;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/** Utilidades comuns dos exportadores: tempo limite, tradução de erros HTTP e corte de textos. */
final class ProviderCalls {

    private static final Logger log = LoggerFactory.getLogger(ProviderCalls.class);

    private ProviderCalls() {}

    static RestClient.Builder withTimeout(RestClient.Builder builder) {
        java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(30));
        return builder.requestFactory(factory);
    }

    /** Executa a chamada e traduz falhas HTTP para {@link IntegrationProviderException} (sem vazar corpo nem token). */
    static <T> T run(String service, Supplier<T> call) {
        try {
            return call.get();
        } catch (IntegrationProviderException e) {
            throw e;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("{} respondeu HTTP {}: {}", service, status, errorDetail(e.getResponseBodyAsString()));
            if (status == 401 || status == 403) {
                throw new IntegrationProviderException(Kind.AUTH, "A conexão com o " + service + " expirou ou perdeu a permissão. Conecte de novo.");
            }
            if (status == 404) {
                throw new IntegrationProviderException(Kind.BAD_TARGET, "O " + service + " não encontrou o destino escolhido. Confira se ele ainda existe e foi compartilhado com o Ouvira.");
            }
            if (status == 429) {
                throw new IntegrationProviderException(Kind.RATE_LIMIT, "O " + service + " pediu para esperar um pouco. Tente de novo em instantes.");
            }
            throw new IntegrationProviderException(Kind.FAILED, "O " + service + " não aceitou o pedido agora. Tente de novo em instantes.");
        } catch (ResourceAccessException e) {
            log.warn("{} não respondeu: {}", service, e.getMessage());
            throw new IntegrationProviderException(Kind.FAILED, "Não consegui falar com o " + service + " agora. Tente de novo em instantes.");
        }
    }

    private static final java.util.regex.Pattern SECRET_FIELD = java.util.regex.Pattern.compile(
            "(?i)(\"?[a-z_]*(?:token|secret|code|key|password|authorization)[a-z_]*\"?\\s*[:=]\\s*)(\"[^\"]*\"|[^\\s,&}]+)");
    private static final java.util.regex.Pattern BEARER = java.util.regex.Pattern.compile("(?i)(bearer\\s+|ya29\\.)[A-Za-z0-9._~+/=-]+");

    /**
     * Trecho do corpo do erro para o log, para saber o motivo (ex.: o parâmetro que o Google recusou). Nunca leva
     * token: campos com token, secret, code, key ou senha viram ***, e o texto é cortado e fica numa linha só.
     */
    static String errorDetail(String body) {
        if (body == null || body.isBlank()) return "(sem corpo)";
        String clean = BEARER.matcher(body).replaceAll("***");
        clean = SECRET_FIELD.matcher(clean).replaceAll("$1***");
        clean = clean.replaceAll("\\s+", " ").trim();
        return cut(clean, 300);
    }

    static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    static String cut(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, Math.max(0, max - 1)) + "…";
    }
}
