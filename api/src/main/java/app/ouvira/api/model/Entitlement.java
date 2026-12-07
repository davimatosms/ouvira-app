package app.ouvira.api.model;

/** O que um plano permite. Todo recurso pago passa por {@code PlanService.has(userId, Entitlement)}. */
public enum Entitlement {
    /** Ouvir o áudio guardado de novo (player e baixar). */
    AUDIO_REPLAY,
    /** Robô que entra na reunião (agenda ou link). */
    BOT,
    /** Notas ao vivo durante a reunião. */
    LIVE_NOTES,
    /** Perguntar também sobre e-mails encaminhados. */
    ASK_EMAIL,
    /** Integrações completas: envio automático, webhooks, MCP. */
    INTEGRATIONS_FULL,
    /** Salesforce e HubSpot. */
    CRM,
    /** Workspace com licenças e administração. */
    WORKSPACE
}
