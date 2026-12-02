package app.ouvira.api.dto;

import java.time.OffsetDateTime;

public record ShareLinkResponse(String url, boolean includeTranscript, OffsetDateTime expiresAt) {}
