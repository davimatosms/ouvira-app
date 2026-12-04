package app.ouvira.api.dto;

/** Database (Notion), lista (Trello) ou canal (Slack). {@code detail} é o quadro, no Trello; nulo nos outros. */
public record IntegrationTargetResponse(String id, String name, String detail) {}
