package app.ouvira.api.repository;

import app.ouvira.api.model.BotSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BotSettingsRepository extends JpaRepository<BotSettings, Long> {}
