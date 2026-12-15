package app.ouvira.api.provider;

import app.ouvira.api.exception.LlmException;
import app.ouvira.api.exception.LlmRateLimitException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongConsumer;
import java.util.stream.Collectors;
import app.ouvira.api.service.GroqQuotaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** LLM da Groq (API compatível com OpenAI). Só existe quando há chave; sem ela vale o fake. */
@Component
@ConditionalOnExpression("!'${ouvira.groq.api-key:}'.isBlank()")
public class GroqLlmClient implements LlmClient {

    static final String URL = "https://api.groq.com/openai/v1/chat/completions";
    static final int MAX_RATE_LIMIT_ATTEMPTS = 3;
    static final long MAX_WAIT_SEC = 60;

    private static final Logger log = LoggerFactory.getLogger(GroqLlmClient.class);

    private final RestClient http;
    private final ObjectMapper mapper;
    private final Validator validator;
    private final String model;
    private final LongConsumer sleeper;
    private final GroqQuotaService quota;

    @Autowired
    public GroqLlmClient(RestClient.Builder builder, ObjectMapper mapper, Validator validator,
                         @Value("${ouvira.groq.api-key}") String apiKey,
                         @Value("${ouvira.groq.llm-model:openai/gpt-oss-120b}") String model,
                         GroqQuotaService quota) {
        this(withTimeout(builder), mapper, validator, apiKey, model, GroqLlmClient::sleepSeconds, quota);
    }

    GroqLlmClient(RestClient.Builder builder, ObjectMapper mapper, Validator validator, String apiKey, String model,
                  LongConsumer sleeper, GroqQuotaService quota) {
        this.quota = quota;
        this.http = builder
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultStatusHandler(status -> true, (req, res) -> { })
                .build();
        this.mapper = mapper;
        this.validator = validator;
        this.model = model;
        this.sleeper = sleeper;
    }

    /** Cliente de produção: com tempo limite de leitura. */
    static RestClient.Builder withTimeout(RestClient.Builder builder) {
        java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(120));
        return builder.requestFactory(factory);
    }

    @Override
    public String modelName() {
        return model;
    }

    @Override
    public <T> T structured(String prompt, Class<T> schema) {
        return structured(prompt, schema, model);
    }

    @Override
    public <T> T structured(String prompt, Class<T> schema, String modelOverride) {
        String useModel = modelOverride == null || modelOverride.isBlank() ? model : modelOverride.strip();
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "user", "content", prompt));

        String content = complete(messages, useModel);
        try {
            return parse(content, schema);
        } catch (InvalidJson first) {
            log.warn("Groq devolveu JSON inválido, tentando de novo: {}", first.getMessage());
            messages.add(Map.of("role", "assistant", "content", content));
            messages.add(Map.of("role", "user", "content",
                    "Seu JSON está inválido: " + first.getMessage()
                            + ". Responda de novo apenas com o JSON corrigido, seguindo o formato pedido."));
            try {
                return parse(complete(messages, useModel), schema);
            } catch (InvalidJson second) {
                throw new LlmException("O modelo não devolveu um JSON válido: " + second.getMessage());
            }
        }
    }

    private String complete(List<Map<String, String>> messages, String useModel) {
        Map<String, Object> body = Map.of(
                "model", useModel,
                "temperature", 0.2,
                "response_format", Map.of("type", "json_object"),
                "messages", messages);

        for (int attempt = 1; ; attempt++) {
            ResponseEntity<String> res = http.post().uri(URL).body(body).retrieve().toEntity(String.class);
            int status = res.getStatusCode().value();
            if (status == 429) {
                long wait = retryAfter(res);
                if (attempt >= MAX_RATE_LIMIT_ATTEMPTS || wait > MAX_WAIT_SEC) {
                    throw new LlmRateLimitException("O limite gratuito da Groq foi atingido. Tente de novo em "
                            + wait + " s.");
                }
                log.warn("Groq 429, esperando {} s (tentativa {}/{})", wait, attempt, MAX_RATE_LIMIT_ATTEMPTS);
                sleeper.accept(wait);
                continue;
            }
            if (status / 100 != 2) {
                throw new LlmException("A Groq respondeu com erro HTTP " + status + ".");
            }
            JsonNode text;
            try {
                JsonNode root = mapper.readTree(res.getBody());
                quota.recordTokens(root.path("usage").path("total_tokens").asLong(0), res.getHeaders());
                text = root.path("choices").path(0).path("message").path("content");
            } catch (Exception e) {
                throw new LlmException("Resposta da Groq ilegível.", e);
            }
            if (!text.isTextual()) throw new LlmException("Resposta da Groq sem conteúdo.");
            return text.asText();
        }
    }

    private <T> T parse(String content, Class<T> schema) {
        T value;
        try {
            value = mapper.readValue(stripFences(content), schema);
        } catch (Exception e) {
            throw new InvalidJson("não foi possível ler o JSON (" + e.getMessage() + ")");
        }
        Set<ConstraintViolation<T>> violations = validator.validate(value);
        if (!violations.isEmpty()) {
            throw new InvalidJson(violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted().collect(Collectors.joining("; ")));
        }
        return value;
    }

    private static String stripFences(String s) {
        String t = s.trim();
        if (t.startsWith("```")) {
            t = t.replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "");
        }
        return t;
    }

    private static long retryAfter(ResponseEntity<?> res) {
        String h = res.getHeaders().getFirst("retry-after");
        try {
            return h == null ? 5 : Math.max(1, (long) Math.ceil(Double.parseDouble(h.trim())));
        } catch (NumberFormatException e) {
            return 5;
        }
    }

    private static void sleepSeconds(long sec) {
        try {
            Thread.sleep(Duration.ofSeconds(sec));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Interrompido enquanto esperava a Groq.", e);
        }
    }

    private static final class InvalidJson extends RuntimeException {
        InvalidJson(String message) {
            super(message);
        }
    }
}
