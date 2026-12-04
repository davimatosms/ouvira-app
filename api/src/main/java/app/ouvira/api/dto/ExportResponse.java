package app.ouvira.api.dto;

/** {@code created}: páginas, cards ou mensagens criados. {@code url}: link do item criado (nulo no Slack). */
public record ExportResponse(String tipo, String conteudo, int created, String url) {}
