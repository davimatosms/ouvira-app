package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

/** JSON pedido ao LLM: a resposta e os números (1, 2...) dos trechos que ele usou. */
public record AskLlmAnswer(@NotBlank String answer, List<Integer> sources) {}
