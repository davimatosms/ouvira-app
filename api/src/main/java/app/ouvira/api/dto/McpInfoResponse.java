package app.ouvira.api.dto;

import java.util.List;

/** Dados para a tela "Conectar ao Claude / ChatGPT": URL do servidor MCP e tokens ativos. */
public record McpInfoResponse(String serverUrl, List<McpTokenResponse> tokens) {}
