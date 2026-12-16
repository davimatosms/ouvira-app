package app.ouvira.api.service;

import app.ouvira.api.dto.AskHistoryResponse;
import app.ouvira.api.dto.AskResponse;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.repository.AskHistoryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Guarda e lista as perguntas que cada pessoa fez no Perguntar. Gravar nunca derruba a resposta. */
@Service
public class AskHistoryService {

    static final int DEFAULT_LIMIT = 20;
    static final int MAX_LIMIT = 50;

    private static final Logger log = LoggerFactory.getLogger(AskHistoryService.class);
    private static final TypeReference<List<AskResponse.Citation>> CITATIONS = new TypeReference<>() {};

    private final AskHistoryRepository history;
    private final ObjectMapper json;

    public AskHistoryService(AskHistoryRepository history, ObjectMapper json) {
        this.history = history;
        this.json = json;
    }

    /** Grava a pergunta respondida; qualquer falha vira só log. */
    public void record(long userId, String question, AskResponse response) {
        try {
            history.insert(userId, question, response.answer(), json.writeValueAsString(response.citations()));
        } catch (Exception e) {
            log.warn("Não foi possível guardar a pergunta no histórico: {}", e.toString());
        }
    }

    public List<AskHistoryResponse> list(long userId, Integer limit) {
        int n = limit == null ? DEFAULT_LIMIT : Math.max(1, Math.min(limit, MAX_LIMIT));
        return history.findByUser(userId, n).stream()
                .map(r -> new AskHistoryResponse(r.publicId() != null ? r.publicId().toString() : String.valueOf(r.id()), r.question(), r.answer(), citations(r.citationsJson()),
                        r.createdAt()))
                .toList();
    }

    public void delete(long userId, long id) {
        if (!history.delete(userId, id)) throw new NotFoundException("Pergunta não encontrada.");
    }

    /** {@code raw}: id público (UUID) ou, na transição do #161, o número antigo. */
    public void delete(long userId, String raw) {
        if (raw != null && !raw.isEmpty() && raw.length() <= 18 && raw.chars().allMatch(Character::isDigit)) {
            delete(userId, Long.parseLong(raw));
            return;
        }
        java.util.UUID publicId;
        try {
            if (raw == null || raw.length() != 36) throw new IllegalArgumentException();
            publicId = java.util.UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            throw new NotFoundException("Pergunta não encontrada.");
        }
        if (!history.deleteByPublicId(userId, publicId)) throw new NotFoundException("Pergunta não encontrada.");
    }

    private List<AskResponse.Citation> citations(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            return json.readValue(raw, CITATIONS);
        } catch (JsonProcessingException e) {
            log.warn("Citações ilegíveis no histórico do Perguntar: {}", e.getOriginalMessage());
            return List.of();
        }
    }
}
