package app.ouvira.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BotJoinRequest(@NotBlank @Size(max = 2000) String meetingUrl) {}
