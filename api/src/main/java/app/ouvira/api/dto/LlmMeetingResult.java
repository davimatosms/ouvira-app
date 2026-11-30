package app.ouvira.api.dto;

import java.util.List;

/** JSON que o LLM devolve para uma reunião: resumo, decisões e tarefas. */
public record LlmMeetingResult(String resumo, List<String> decisoes, List<TarefaDraft> tarefas) {

    public record TarefaDraft(String responsavel, String tarefa, String prazo) {}
}
